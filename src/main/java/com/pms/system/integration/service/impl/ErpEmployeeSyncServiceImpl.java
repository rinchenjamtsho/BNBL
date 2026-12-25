package com.pms.system.integration.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.repository.EmployeeLifecycleHistoryRepository;
import com.pms.system.employee.repository.EmployeeReportingHistoryRepository;
import com.pms.system.enums.EmploymentStatus;
import com.pms.system.integration.dto.ErpEmployeeEvent;
import com.pms.system.integration.service.ErpEmployeeSyncService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeLifecycleHistory;
import com.pms.system.pms.entity.EmployeeReportingHistory;
import com.pms.system.pms.entity.ErpEmployeeEventRecord;
import com.pms.system.pms.repository.ErpEmployeeEventRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ErpEmployeeSyncServiceImpl implements ErpEmployeeSyncService {

	private final EmployeeRepository employeeRepository;
	private final EmployeeLifecycleHistoryRepository lifecycleHistoryRepository;
	private final EmployeeReportingHistoryRepository reportingHistoryRepository;
	private final ErpEmployeeEventRepository eventRepository;
	private final JdbcTemplate jdbcTemplate;

	@Override
	@Transactional
	public SyncResult process(ErpEmployeeEvent event) {
		validate(event);
		String payloadHash = payloadHash(event);
		Optional<ErpEmployeeEventRecord> previousEvent = eventRepository
				.findBySourceEventId(event.eventId().trim());
		if (previousEvent.isPresent()) {
			ErpEmployeeEventRecord previous = previousEvent.get();
			if (!previous.getPayloadHash().equals(payloadHash)) {
				throw new ResponseStatusException(HttpStatus.CONFLICT,
						"An ERP event ID cannot be reused with a different payload.");
			}
			if ("PROCESSED".equals(previous.getProcessingStatus())
					|| "STALE".equals(previous.getProcessingStatus())) {
				return new SyncResult(previous.getSourceEventId(), previous.getProcessingStatus(),
						previous.getResultMessage());
			}
			previous.setProcessingStatus("PROCESSING");
			previous.setResultMessage(null);
		}

		Employee employee = employeeRepository.findByEmployeeCodeIgnoreCase(event.employeeCode().trim())
				.orElse(null);
		Employee manager = resolveManager(event, employee);
		if (employee != null && employee.getErpnextModifiedAt() != null
				&& event.sourceChangedAt().isBefore(employee.getErpnextModifiedAt())) {
			saveEvent(event, payloadHash, "STALE", "Ignored older source event.", "", HttpStatus.OK.value());
			return new SyncResult(event.eventId(), "STALE", "Ignored older source event.");
		}

		String changedFields = changedFields(event, employee, manager);
		if (employee != null) {
			recordSupervisorChange(event, employee, manager);
			updateEmployee(event, manager, employee.getId());
			recordLifecycleHistory(event, employee.getId(), employee, manager);
		} else {
			Long employeeId = insertEmployee(event, manager);
			recordLifecycleHistory(event, employeeId, null, manager);
		}

		saveEvent(event, payloadHash, "PROCESSED", employee == null ? "Employee created." : "Employee updated.",
				changedFields, HttpStatus.OK.value());
		return new SyncResult(event.eventId(), "PROCESSED", employee == null ? "Employee created." : "Employee updated.");
	}

	@Override
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public boolean recordFailure(ErpEmployeeEvent event, int acknowledgmentStatus, String message) {
		if (event == null || blank(event.eventId()) || blank(event.employeeCode()) || event.sourceChangedAt() == null) {
			return false;
		}
		String eventId = event.eventId().trim();
		String hash = payloadHash(event);
		ErpEmployeeEventRecord record = eventRepository.findBySourceEventId(eventId).orElse(null);
		if (record != null && (!hash.equals(record.getPayloadHash())
				|| "PROCESSED".equals(record.getProcessingStatus())
				|| "STALE".equals(record.getProcessingStatus()))) {
			return false;
		}
		boolean firstFailure = record == null || !"FAILED".equals(record.getProcessingStatus());
		if (record == null) {
			record = new ErpEmployeeEventRecord();
			record.setSourceEventId(eventId);
		}
		record.setEmployeeCode(event.employeeCode().trim());
		record.setEventType(blank(event.eventType()) ? "UNKNOWN" : event.eventType().trim().toUpperCase(Locale.ROOT));
		record.setSourceChangedAt(event.sourceChangedAt());
		record.setPayloadHash(hash);
		record.setAuthenticatedSource("ERPNext");
		record.setChangedFields("");
		record.setAcknowledgmentStatus(acknowledgmentStatus);
		record.setProcessingStatus("FAILED");
		record.setResultMessage(message);
		record.setProcessedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		eventRepository.save(record);
		return firstFailure;
	}

	private void validate(ErpEmployeeEvent event) {
		if (event == null || blank(event.eventId()) || blank(event.eventType()) || event.sourceChangedAt() == null
				|| blank(event.employeeCode()) || blank(event.employeeName()) || blank(event.employeeStatus())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Event ID, event type, source timestamp, employee code, name, and status are required.");
		}
		if (!event.eventType().trim().matches("(?i)CREATE|UPDATE|TRANSFER|PROMOTION|SUPERVISOR_CHANGE|STATUS_CHANGE|EXIT")) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported ERP employee event type.");
		}
		try {
			Employee statusCheck = new Employee();
			statusCheck.setEmployeeStatus(event.employeeStatus());
			statusCheck.getEmploymentStatus();
		} catch (IllegalStateException e) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
					"Employee employment status is not a supported value.");
		}
	}

	private void recordSupervisorChange(ErpEmployeeEvent event, Employee employee, Employee manager) {
		Long oldManagerId = employee.getManagerId();
		Long newManagerId = manager == null ? null : manager.getId();
		if (Objects.equals(oldManagerId, newManagerId)) {
			return;
		}

		LocalDateTime effectiveAt = event.sourceChangedAt();
		var activeHistory = reportingHistoryRepository
				.findByEmployee_IdAndActiveTrueOrderByEffectiveFromDesc(employee.getId());
		if (!activeHistory.isEmpty()) {
			EmployeeReportingHistory current = activeHistory.get(0);
			if (!current.getEffectiveFrom().isBefore(effectiveAt.toLocalDate())) {
				throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
						"Supervisor change date must follow the active reporting-history start date.");
			}
			current.setEffectiveTo(effectiveAt.toLocalDate().minusDays(1));
			current.setActive(false);
			reportingHistoryRepository.save(current);
		} else if (oldManagerId != null) {
			if (employee.getDateOfJoining() == null
					|| !employee.getDateOfJoining().isBefore(effectiveAt.toLocalDate())) {
				throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
						"Supervisor history is missing; a valid effective start date is required before changing the supervisor.");
			}
			Employee oldManager = employeeRepository.findById(oldManagerId).orElseThrow(() ->
					new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
							"Existing supervisor reference is invalid; correct the employee hierarchy before changing it."));
			EmployeeReportingHistory previous = EmployeeReportingHistory.builder()
					.employee(employee).manager(oldManager).effectiveFrom(employee.getDateOfJoining())
					.effectiveTo(effectiveAt.toLocalDate().minusDays(1)).active(false).build();
			reportingHistoryRepository.save(previous);
		}

		if (manager != null) {
			EmployeeReportingHistory next = EmployeeReportingHistory.builder()
					.employee(employee).manager(manager).effectiveFrom(effectiveAt.toLocalDate()).active(true).build();
			reportingHistoryRepository.save(next);
		}
	}

	private Employee resolveManager(ErpEmployeeEvent event, Employee employee) {
		if (blank(event.managerEmployeeCode())) {
			return null;
		}
		Employee manager = employeeRepository.findByEmployeeCodeIgnoreCase(event.managerEmployeeCode().trim())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
						"Reporting supervisor does not map to an employee."));
		if (!EmploymentStatus.ACTIVE.equals(manager.getEmploymentStatus())) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
					"Reporting supervisor must be an active employee.");
		}
		if (employee != null && manager.getId().equals(employee.getId())) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
					"An employee cannot report to themselves.");
		}
		Employee cursor = manager;
		while (cursor != null) {
			if (employee != null && employee.getId().equals(cursor.getId())) {
				throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
						"Reporting supervisor would create a circular hierarchy.");
			}
			Long managerId = cursor.getManagerId();
			if (managerId == null) {
				cursor = null;
			} else {
				cursor = employeeRepository.findById(managerId).orElseThrow(() ->
						new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
								"Reporting hierarchy contains an invalid supervisor reference."));
			}
		}
		return manager;
	}

	private void updateEmployee(ErpEmployeeEvent event, Employee manager, Long employeeId) {
		int updated = jdbcTemplate.update("""
				UPDATE tbl_employee SET company_code = ?, company_name = ?, employee_name = ?, gender = ?,
				designation_code = ?, position_job_title = ?, role_band = ?, role_level = ?, employee_type_code = ?,
				employment_type = ?, employee_status = ?, department_code = ?, department = ?, vertical_code = ?,
				vertical = ?, branch_code = ?, branch = ?, email = ?, mobile_number = ?, date_of_joining = ?,
				manager_id = ?, erpnext_modified_at = ?, last_synced_at = ?, updated_at = ?
				WHERE id = ?
				""",
				event.companyCode(), event.companyName(), event.employeeName(), event.gender(), event.designationCode(),
				event.positionJobTitle(), event.roleBand(), event.roleLevel(), event.employeeTypeCode(),
				event.employmentType(), event.employeeStatus(), event.departmentCode(), event.department(),
				event.verticalCode(), event.vertical(), event.branchCode(), event.branch(), event.email(),
				event.mobileNumber(), event.dateOfJoining(), manager == null ? null : manager.getId(),
				event.sourceChangedAt(), LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE), LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE), employeeId);
		if (updated != 1) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Employee record changed during ERP event processing; retry the event.");
		}
	}

	private Long insertEmployee(ErpEmployeeEvent event, Employee manager) {
		Long employeeId = allocateEmployeeId();
		jdbcTemplate.update("""
				INSERT INTO tbl_employee
				(id, company_code, company_name, employee_code, employee_name, gender, designation_code,
				position_job_title, role_band, role_level, employee_type_code, employment_type, employee_status,
				department_code, department, vertical_code, vertical, branch_code, branch, email, mobile_number,
				date_of_joining, manager_id, erpnext_modified_at, last_synced_at, created_at, updated_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				employeeId, event.companyCode(), event.companyName(), event.employeeCode().trim(), event.employeeName(),
				event.gender(), event.designationCode(), event.positionJobTitle(), event.roleBand(), event.roleLevel(),
				event.employeeTypeCode(), event.employmentType(), event.employeeStatus(), event.departmentCode(),
				event.department(), event.verticalCode(), event.vertical(), event.branchCode(), event.branch(),
				event.email(), event.mobileNumber(), event.dateOfJoining(), manager == null ? null : manager.getId(),
				event.sourceChangedAt(), LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE), LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE), LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		return employeeId;
	}

	private void recordLifecycleHistory(ErpEmployeeEvent event, Long employeeId, Employee previous, Employee manager) {
		EmployeeLifecycleHistory history = new EmployeeLifecycleHistory();
		history.setEmployeeId(employeeId);
		history.setSourceEventId(event.eventId().trim());
		history.setEventType(event.eventType().trim().toUpperCase(Locale.ROOT));
		history.setSourceChangedAt(event.sourceChangedAt());
		history.setPreviousDepartment(previous == null ? null : previous.getDepartment());
		history.setNewDepartment(event.department());
		history.setPreviousVertical(previous == null ? null : previous.getVertical());
		history.setNewVertical(event.vertical());
		history.setPreviousBranch(previous == null ? null : previous.getBranch());
		history.setNewBranch(event.branch());
		history.setPreviousDesignation(previous == null ? null : previous.getDesignationCode());
		history.setNewDesignation(event.designationCode());
		history.setPreviousPosition(previous == null ? null : previous.getPositionJobTitle());
		history.setNewPosition(event.positionJobTitle());
		history.setPreviousRoleBand(previous == null ? null : previous.getRoleBand());
		history.setNewRoleBand(event.roleBand());
		history.setPreviousEmploymentStatus(previous == null ? null : previous.getEmployeeStatus());
		history.setNewEmploymentStatus(event.employeeStatus());
		history.setPreviousManagerId(previous == null ? null : previous.getManagerId());
		history.setNewManagerId(manager == null ? null : manager.getId());
		history.setPreviousDateOfJoining(previous == null ? null : previous.getDateOfJoining());
		history.setNewDateOfJoining(event.dateOfJoining());
		lifecycleHistoryRepository.save(history);
	}

	private Long allocateEmployeeId() {
		jdbcTemplate.update("""
				INSERT INTO tbl_employee_id_sequence (sequence_name, next_value)
				SELECT 'employee', COALESCE(MAX(id), 0) + 1 FROM tbl_employee
				ON DUPLICATE KEY UPDATE sequence_name = 'employee'
				""");
		jdbcTemplate.update("UPDATE tbl_employee_id_sequence SET next_value = next_value + 1 "
				+ "WHERE sequence_name = 'employee'");
		Long allocatedId = jdbcTemplate.queryForObject(
				"SELECT next_value - 1 FROM tbl_employee_id_sequence WHERE sequence_name = 'employee'", Long.class);
		if (allocatedId == null) {
			throw new IllegalStateException("Unable to allocate an employee record ID.");
		}
		return allocatedId;
	}

	private void saveEvent(ErpEmployeeEvent event, String hash, String status, String message,
			String changedFields, int acknowledgmentStatus) {
		ErpEmployeeEventRecord record = eventRepository.findBySourceEventId(event.eventId().trim())
				.orElseGet(ErpEmployeeEventRecord::new);
		record.setSourceEventId(event.eventId().trim());
		record.setEmployeeCode(event.employeeCode().trim());
		record.setEventType(event.eventType().trim().toUpperCase(Locale.ROOT));
		record.setSourceChangedAt(event.sourceChangedAt());
		record.setPayloadHash(hash);
		record.setAuthenticatedSource("ERPNext");
		record.setChangedFields(changedFields);
		record.setAcknowledgmentStatus(acknowledgmentStatus);
		record.setProcessingStatus(status);
		record.setResultMessage(message);
		record.setProcessedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		eventRepository.save(record);
	}

	private String changedFields(ErpEmployeeEvent event, Employee previous, Employee manager) {
		ArrayList<String> changed = new ArrayList<>();
		if (previous == null) {
			changed.add("employeeCode");
			addPresentFields(event, changed);
			if (manager != null) {
				changed.add("managerEmployeeCode");
			}
			return String.join(",", changed);
		}

		addIfChanged(changed, "companyCode", previous.getCompanyCode(), event.companyCode());
		addIfChanged(changed, "companyName", previous.getCompanyName(), event.companyName());
		addIfChanged(changed, "employeeName", previous.getEmployeeName(), event.employeeName());
		addIfChanged(changed, "gender", previous.getGender(), event.gender());
		addIfChanged(changed, "designationCode", previous.getDesignationCode(), event.designationCode());
		addIfChanged(changed, "positionJobTitle", previous.getPositionJobTitle(), event.positionJobTitle());
		addIfChanged(changed, "roleBand", previous.getRoleBand(), event.roleBand());
		addIfChanged(changed, "roleLevel", previous.getRoleLevel(), event.roleLevel());
		addIfChanged(changed, "employeeTypeCode", previous.getEmployeeTypeCode(), event.employeeTypeCode());
		addIfChanged(changed, "employmentType", previous.getEmploymentType(), event.employmentType());
		addIfChanged(changed, "employeeStatus", previous.getEmployeeStatus(), event.employeeStatus());
		addIfChanged(changed, "departmentCode", previous.getDepartmentCode(), event.departmentCode());
		addIfChanged(changed, "department", previous.getDepartment(), event.department());
		addIfChanged(changed, "verticalCode", previous.getVerticalCode(), event.verticalCode());
		addIfChanged(changed, "vertical", previous.getVertical(), event.vertical());
		addIfChanged(changed, "branchCode", previous.getBranchCode(), event.branchCode());
		addIfChanged(changed, "branch", previous.getBranch(), event.branch());
		addIfChanged(changed, "email", previous.getEmail(), event.email());
		addIfChanged(changed, "mobileNumber", previous.getMobileNumber(), event.mobileNumber());
		addIfChanged(changed, "dateOfJoining", previous.getDateOfJoining(), event.dateOfJoining());
		addIfChanged(changed, "managerId", previous.getManagerId(), manager == null ? null : manager.getId());
		return String.join(",", changed);
	}

	private void addPresentFields(ErpEmployeeEvent event, ArrayList<String> fields) {
		addIfPresent(fields, "companyCode", event.companyCode());
		addIfPresent(fields, "companyName", event.companyName());
		addIfPresent(fields, "employeeName", event.employeeName());
		addIfPresent(fields, "gender", event.gender());
		addIfPresent(fields, "designationCode", event.designationCode());
		addIfPresent(fields, "positionJobTitle", event.positionJobTitle());
		addIfPresent(fields, "roleBand", event.roleBand());
		addIfPresent(fields, "roleLevel", event.roleLevel());
		addIfPresent(fields, "employeeTypeCode", event.employeeTypeCode());
		addIfPresent(fields, "employmentType", event.employmentType());
		addIfPresent(fields, "employeeStatus", event.employeeStatus());
		addIfPresent(fields, "departmentCode", event.departmentCode());
		addIfPresent(fields, "department", event.department());
		addIfPresent(fields, "verticalCode", event.verticalCode());
		addIfPresent(fields, "vertical", event.vertical());
		addIfPresent(fields, "branchCode", event.branchCode());
		addIfPresent(fields, "branch", event.branch());
		addIfPresent(fields, "email", event.email());
		addIfPresent(fields, "mobileNumber", event.mobileNumber());
		addIfPresent(fields, "dateOfJoining", event.dateOfJoining());
	}

	private void addIfChanged(List<String> fields, String name, Object previous, Object next) {
		if (!Objects.equals(previous, next)) {
			fields.add(name);
		}
	}

	private void addIfPresent(List<String> fields, String name, Object value) {
		if (value != null && (!(value instanceof String text) || !text.isBlank())) {
			fields.add(name);
		}
	}

	private String payloadHash(ErpEmployeeEvent event) {
		try {
			byte[] payload = event.toString().getBytes(StandardCharsets.UTF_8);
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(payload));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 is unavailable.", e);
		}
	}

	private boolean blank(String value) {
		return value == null || value.isBlank();
	}
}
