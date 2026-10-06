package com.pms.system.goalsheet.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.mapper.GoalSheetMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.util.GetCurrentUserUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class GoalSheetServiceImpl implements GoalSheetService {

	private final GoalSheetRepository goalSheetRepository;
	private final GoalRepository goalRepository;
	private final NotificationService notificationService;
	private final AuditLogService auditLogService;
	private final UserRepository userRepository;

	private final EmployeeRepository employeeRepository;

	private final PerformanceCycleRepository performanceCycleRepository;

	private final GoalSheetMapper goalSheetMapper;

	private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	@Override
	public GoalSheetDTO createGoalSheet(GoalSheetDTO dto) {

		log.info("Creating goal sheet: {}", dto.getSheetCode());

		if (goalSheetRepository.existsBySheetCode(dto.getSheetCode())) {
			throw new IllegalArgumentException("Goal sheet code already exists: " + dto.getSheetCode()
					+ ". Enter a unique sheet code and try again.");
		}

		GoalSheet goalSheet = goalSheetMapper.toEntity(dto);

		if (dto.getEmployeeId() != null) {
			employeeRepository.findById(dto.getEmployeeId()).ifPresentOrElse(
					employee -> goalSheet.setEmployeeId(employee.getId()),
					() -> log.warn("Employee not found with ID: {}, proceeding without employee assignment", dto.getEmployeeId())
			);
		}

		if (dto.getPerformanceCycleId() != null) {
			PerformanceCycle cycle = performanceCycleRepository.findById(dto.getPerformanceCycleId())
					.orElseThrow(() -> new RuntimeException(
							"Performance cycle not found with ID: " + dto.getPerformanceCycleId()));
			goalSheet.setPerformanceCycleId(cycle.getId());
		}

		if (dto.getSupervisorId() != null) {
			employeeRepository.findById(dto.getSupervisorId()).ifPresentOrElse(
					supervisor -> goalSheet.setSupervisorId(supervisor.getId()),
					() -> log.warn("Supervisor not found with ID: {}, proceeding without supervisor assignment", dto.getSupervisorId())
			);
		}

		if (goalSheet.getActive() == null) {
			goalSheet.setActive(true);
		}

		if (goalSheet.getStatus() == null) {
			goalSheet.setStatus(ApplicationStatus.DRAFT);
		}

		GoalSheet savedGoalSheet = goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(savedGoalSheet, AuditActionType.CREATED, null, savedGoalSheet.getStatus().name(),
				"Goal sheet created.");
		notifyEmployee(savedGoalSheet.getSupervisorId(), "GOAL_APPROVAL", "Goal sheet assigned",
				"Goal sheet " + savedGoalSheet.getSheetTitle() + " is ready for supervisor review.",
				"/goal-sheets/all");

		log.info("Goal sheet created successfully. ID: {}", savedGoalSheet.getId());

		GoalSheetDTO resultDto = goalSheetMapper.toDTO(savedGoalSheet);
		if (savedGoalSheet.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(savedGoalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
				resultDto.setPerformanceCycleName(cycle.getCycleName());
			});
		}
		return resultDto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getAllGoalSheets() {
		return goalSheetRepository.findAll().stream().map(goalSheet -> {
			GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
			dto.setTotalWeightage(calculateTotalWeightage(goalSheet.getId()).doubleValue());
			if (goalSheet.getPerformanceCycleId() != null) {
				performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
					dto.setPerformanceCycleName(cycle.getCycleName());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getActiveGoalSheets() {
		return goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc().stream().map(goalSheet -> {
			GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
			if (goalSheet.getPerformanceCycleId() != null) {
				performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
					dto.setPerformanceCycleName(cycle.getCycleName());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public GoalSheetDTO getGoalSheetById(Long id) {
		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
		if (goalSheet.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
				dto.setPerformanceCycleName(cycle.getCycleName());
			});
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public GoalSheetDTO getGoalSheetByCode(String sheetCode) {
		GoalSheet goalSheet = goalSheetRepository.findBySheetCode(sheetCode)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with code: " + sheetCode));
		GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
		if (goalSheet.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
				dto.setPerformanceCycleName(cycle.getCycleName());
			});
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getByEmployeeId(Long employeeId) {
		return goalSheetRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.map(goalSheet -> {
					GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
					if (goalSheet.getPerformanceCycleId() != null) {
						performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
							dto.setPerformanceCycleName(cycle.getCycleName());
						});
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getBySupervisorId(Long supervisorId) {
		return goalSheetRepository.findBySupervisorIdOrderByCreatedAtDesc(supervisorId).stream()
				.map(goalSheet -> {
					GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
					if (goalSheet.getPerformanceCycleId() != null) {
						performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
							dto.setPerformanceCycleName(cycle.getCycleName());
						});
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getByPerformanceCycleId(Long performanceCycleId) {
		return goalSheetRepository.findByPerformanceCycleIdOrderByCreatedAtDesc(performanceCycleId).stream()
				.map(goalSheet -> {
					GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
					if (goalSheet.getPerformanceCycleId() != null) {
						performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
							dto.setPerformanceCycleName(cycle.getCycleName());
						});
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getByStatus(ApplicationStatus status) {
		return goalSheetRepository.findByStatusOrderByCreatedAtDesc(status).stream().map(goalSheet -> {
			GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
			if (goalSheet.getPerformanceCycleId() != null) {
				performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
					dto.setPerformanceCycleName(cycle.getCycleName());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	public GoalSheetDTO updateGoalSheet(Long id, GoalSheetDTO dto) {
		log.info("Updating goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		ensureGoalSheetEditable(goalSheet);

		if (dto.getSheetCode() != null && !dto.getSheetCode().equalsIgnoreCase(goalSheet.getSheetCode())) {
			if (goalSheetRepository.existsBySheetCode(dto.getSheetCode())) {
				throw new RuntimeException("Goal sheet code already exists: " + dto.getSheetCode());
			}
		}

		if (dto.getEmployeeId() != null) {
			employeeRepository.findById(dto.getEmployeeId()).ifPresentOrElse(
					employee -> goalSheet.setEmployeeId(employee.getId()),
					() -> log.warn("Employee not found with ID: {}, proceeding without employee assignment", dto.getEmployeeId())
			);
		}

		if (dto.getPerformanceCycleId() != null) {
			PerformanceCycle cycle = performanceCycleRepository.findById(dto.getPerformanceCycleId())
					.orElseThrow(() -> new RuntimeException(
							"Performance cycle not found with ID: " + dto.getPerformanceCycleId()));
			goalSheet.setPerformanceCycleId(cycle.getId());
		}

		if (dto.getSupervisorId() != null) {
			employeeRepository.findById(dto.getSupervisorId()).ifPresentOrElse(
					supervisor -> goalSheet.setSupervisorId(supervisor.getId()),
					() -> log.warn("Supervisor not found with ID: {}, proceeding without supervisor assignment", dto.getSupervisorId())
			);
		}

		goalSheetMapper.updateEntity(dto, goalSheet);

		GoalSheet updatedGoalSheet = goalSheetRepository.save(goalSheet);

		log.info("Goal sheet updated successfully. ID: {}", updatedGoalSheet.getId());

		GoalSheetDTO resultDto = goalSheetMapper.toDTO(updatedGoalSheet);
		if (updatedGoalSheet.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(updatedGoalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
				resultDto.setPerformanceCycleName(cycle.getCycleName());
			});
		}
		return resultDto;
	}

	@Override
	public void submitGoalSheet(Long id) {
		log.info("Submitting goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		if (goalSheet.getStatus() != ApplicationStatus.DRAFT
				&& goalSheet.getStatus() != ApplicationStatus.REVISION_REQUESTED) {
			throw new IllegalStateException("Goal sheet can only be submitted from DRAFT or REVISION_REQUESTED status");
		}
		List<Goal> goals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(id);
		if (goals.isEmpty()) {
			throw new IllegalStateException("Add goals totaling 100% weightage before submitting the goal sheet.");
		}
		BigDecimal totalWeightage = calculateTotalWeightage(id);
		if (totalWeightage.compareTo(BigDecimal.valueOf(100)) != 0) {
			throw new IllegalStateException("Goal weightages must total exactly 100% before submission.");
		}

		ApplicationStatus previousStatus = goalSheet.getStatus();
		goalSheet.setStatus(ApplicationStatus.SUBMITTED);
		goalSheet.setTotalWeightage(totalWeightage.doubleValue());
		goalSheet.setSubmittedAt(LocalDateTime.now());
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.SUBMITTED, previousStatus.name(),
				goalSheet.getStatus().name(), "Goal sheet submitted for supervisor review.");
		notifyEmployee(goalSheet.getSupervisorId(), "GOAL_APPROVAL", "Goal sheet approval required",
				"Goal sheet " + goalSheet.getSheetTitle() + " is waiting for your review.", "/goal-sheets/all");

		log.info("Goal sheet submitted successfully. ID: {}", id);
	}

	@Override
	public void sendRevisedGoalSheetToEmployee(Long id) {
		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		if (goalSheet.getStatus() != ApplicationStatus.REVISION_REQUESTED) {
			throw new IllegalStateException("Only a goal sheet returned for revision can be sent back to the employee.");
		}
		List<Goal> goals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(id);
		if (goals.isEmpty()) {
			throw new IllegalStateException("Add goal objectives before sending the revised sheet to the employee.");
		}
		BigDecimal totalWeightage = calculateTotalWeightage(id);
		if (totalWeightage.compareTo(BigDecimal.valueOf(100)) != 0) {
			throw new IllegalStateException("Goal weightages must total exactly 100% before sending the revised sheet to the employee.");
		}

		ApplicationStatus previousStatus = goalSheet.getStatus();
		goalSheet.setStatus(ApplicationStatus.DRAFT);
		goalSheet.setTotalWeightage(totalWeightage.doubleValue());
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.SUBMITTED, previousStatus.name(),
				goalSheet.getStatus().name(), "Supervisor returned revised goal sheet to employee for review.");
		notifyEmployee(goalSheet.getEmployeeId(), "GOAL_APPROVAL", "Revised goal sheet ready for review",
				"Your supervisor updated " + goalSheet.getSheetTitle()
						+ ". Review the objectives and accept or request another revision.",
				"/goals/all");
	}

	@Override
	public void approveGoalSheet(Long id, String comments) {
		log.info("Approving goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		if (goalSheet.getStatus() != ApplicationStatus.SUBMITTED) {
			throw new IllegalStateException("Goal sheet can only be approved from SUBMITTED status");
		}

		ApplicationStatus previousStatus = goalSheet.getStatus();
		goalSheet.setStatus(ApplicationStatus.APPROVED);
		goalSheet.setApprovedAt(LocalDateTime.now());
		goalSheet.setSupervisorComments(comments);
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.APPROVED, previousStatus.name(),
				goalSheet.getStatus().name(), "Supervisor approved the goal sheet.");
		notifyEmployee(goalSheet.getEmployeeId(), "GOAL_APPROVAL", "Goal sheet approved",
				"Goal sheet " + goalSheet.getSheetTitle() + " was approved. Please review and accept it.",
				"/goal-sheets/all");

		log.info("Goal sheet approved successfully. ID: {}", id);
	}

	@Override
	public void requestRevision(Long id, String comments) {
		requestRevision(id, comments, false);
	}

	@Override
	public void requestRevisionByEmployee(Long id, String comments) {
		requestRevision(id, comments, true);
	}

	private void requestRevision(Long id, String comments, boolean requestedByEmployee) {
		log.info("Requesting revision for goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		if (comments == null || comments.isBlank()) {
			throw new IllegalArgumentException("A revision request must include a justification.");
		}

		if (goalSheet.getStatus() != ApplicationStatus.DRAFT
				&& goalSheet.getStatus() != ApplicationStatus.SUBMITTED
				&& goalSheet.getStatus() != ApplicationStatus.APPROVED) {
			throw new IllegalStateException("A revision can only be requested before the goal sheet is accepted.");
		}

		ApplicationStatus previousStatus = goalSheet.getStatus();
		goalSheet.setStatus(ApplicationStatus.REVISION_REQUESTED);
		goalSheet.setRevisionRequestedAt(LocalDateTime.now());
		if (requestedByEmployee) {
			goalSheet.setEmployeeComments(comments.trim());
		} else {
			goalSheet.setSupervisorComments(comments.trim());
		}
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.RETURNED, previousStatus.name(),
				goalSheet.getStatus().name(),
				(requestedByEmployee ? "Employee requested revision: " : "Supervisor requested revision: ") + comments.trim());
		if (requestedByEmployee) {
			notifyEmployee(goalSheet.getSupervisorId(), "GOAL_REVISION", "Goal sheet revision requested",
					"The employee returned " + goalSheet.getSheetTitle() + " for revision: " + comments.trim(),
					"/goal-sheets/edit/" + goalSheet.getId() + "?tab=goals");
		} else {
			notifyEmployee(goalSheet.getEmployeeId(), "GOAL_REVISION", "Goal sheet revision requested",
					"Revision required for " + goalSheet.getSheetTitle() + ": " + comments.trim(), "/goal-sheets/all");
		}

		log.info("Goal sheet revision requested successfully. ID: {}", id);
	}

	@Override
	public void acceptGoalSheet(Long id) {
		log.info("Accepting goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		if (goalSheet.getStatus() != ApplicationStatus.DRAFT
				&& goalSheet.getStatus() != ApplicationStatus.SUBMITTED
				&& goalSheet.getStatus() != ApplicationStatus.APPROVED) {
			throw new IllegalStateException("Goal sheet can only be accepted while awaiting employee confirmation.");
		}

		List<Goal> goals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(id);
		if (goals.isEmpty()) {
			throw new IllegalStateException("Add goals totaling 100% weightage before accepting the goal sheet.");
		}
		BigDecimal totalWeightage = calculateTotalWeightage(id);
		if (totalWeightage.compareTo(BigDecimal.valueOf(100)) != 0) {
			throw new IllegalStateException("Goal weightages must total exactly 100% before acceptance.");
		}

		ApplicationStatus previousStatus = goalSheet.getStatus();
		goalSheet.setStatus(ApplicationStatus.ACCEPTED);
		goals.forEach(goal -> {
			if (goal.getStatus() != com.pms.system.enums.KpiStatus.COMPLETED) {
				goal.setStatus(com.pms.system.enums.KpiStatus.IN_PROGRESS);
			}
		});
		goalRepository.saveAll(goals);
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.COMPLETED, previousStatus.name(),
				goalSheet.getStatus().name(), "Employee accepted and finalized the goal sheet.");
		notifyEmployee(goalSheet.getSupervisorId(), "GOAL_APPROVAL", "Goal sheet accepted",
				"Goal sheet " + goalSheet.getSheetTitle() + " was accepted by the employee.", "/goal-sheets/all");

		log.info("Goal sheet accepted successfully. ID: {}", id);
	}

	@Override
	public void extendDeadline(Long id, String newDeadline) {
		log.info("Extending deadline for goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		goalSheet.setExtendedDeadline(LocalDateTime.parse(newDeadline, DATE_FORMATTER));
		goalSheetRepository.save(goalSheet);

		log.info("Goal sheet deadline extended successfully. ID: {}", id);
	}

	@Override
	public void deactivateGoalSheet(Long id) {
		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		goalSheet.setActive(false);
		goalSheetRepository.save(goalSheet);
		log.info("Goal sheet deactivated successfully. ID: {}", id);
	}

	@Override
	public void activateGoalSheet(Long id) {
		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		goalSheet.setActive(true);
		goalSheetRepository.save(goalSheet);
		log.info("Goal sheet activated successfully. ID: {}", id);
	}

	private void ensureGoalSheetEditable(GoalSheet goalSheet) {
		if (goalSheet.getStatus() != ApplicationStatus.DRAFT
				&& goalSheet.getStatus() != ApplicationStatus.REVISION_REQUESTED) {
			throw new IllegalStateException("Only draft or revision-requested goal sheets can be edited.");
		}
	}

	private BigDecimal calculateTotalWeightage(Long goalSheetId) {
		return goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(goalSheetId).stream()
				.map(goal -> goal.getWeightage() == null ? BigDecimal.ZERO : BigDecimal.valueOf(goal.getWeightage()))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private void recordGoalSheetChange(GoalSheet goalSheet, AuditActionType action, String oldValue,
			String newValue, String details) {
		String username = GetCurrentUserUtil.getCurrentUsername();
		AuditLogDTO audit = new AuditLogDTO();
		audit.setLogCode("AUD" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		audit.setUsername(username);
		userRepository.findByUsername(username).ifPresent(user -> audit.setUserId(user.getId()));
		audit.setActionType(action);
		audit.setEntityType(AuditEntityType.GOAL_SHEET);
		audit.setEntityId(goalSheet.getId());
		audit.setOldValue(oldValue);
		audit.setNewValue(newValue);
		audit.setDetails(details);
		auditLogService.createAuditLog(audit);
	}

	private void notifyEmployee(Long employeeId, String type, String subject, String message, String link) {
		if (employeeId == null) {
			return;
		}
		if (employeeRepository.findById(employeeId).isEmpty()) {
			log.warn("Skipping goal sheet notification because employee {} does not exist", employeeId);
			return;
		}
		NotificationDTO notification = new NotificationDTO();
		notification.setNotificationCode("NTF" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		notification.setEmployeeId(employeeId);
		notification.setNotificationType(type);
		notification.setSubject(subject);
		notification.setMessage(message);
		notification.setLink(link);
		notification.setPriority("HIGH");
		notificationService.createNotification(notification);
	}
}
