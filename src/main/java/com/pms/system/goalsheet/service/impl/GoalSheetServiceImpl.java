package com.pms.system.goalsheet.service.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.employee.EmployeeIdentityResolver;
import com.pms.system.goalsheet.GoalSheetApprovalRoutingService;
import com.pms.system.goalsheet.GoalSheetApprovalPolicy;
import com.pms.system.master.service.ExecutiveGoalSheetSetterService;
import com.pms.system.goalsheet.GoalSheetWeightageValidator;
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
import com.pms.system.pms.repository.GoalRatingSubmissionRepository;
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
	private final GoalRatingSubmissionRepository goalRatingSubmissionRepository;
	private final NotificationService notificationService;
	private final AuditLogService auditLogService;
	private final UserRepository userRepository;

	private final EmployeeRepository employeeRepository;

	private final PerformanceCycleRepository performanceCycleRepository;

	private final GoalSheetMapper goalSheetMapper;

	private final GoalSheetApprovalRoutingService approvalRoutingService;
	private final ExecutiveGoalSheetSetterService executiveGoalSheetSetterService;

	private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	@Override
	public GoalSheetDTO createGoalSheet(GoalSheetDTO dto) {

		log.info("Creating goal sheet: {}", dto.getSheetCode());
		validateTemplateCode(dto.getTemplateCode());

		if (goalSheetRepository.existsBySheetCode(dto.getSheetCode())) {
			throw new IllegalArgumentException("Goal sheet code already exists: " + dto.getSheetCode()
					+ ". Enter a unique sheet code and try again.");
		}

		GoalSheet goalSheet = goalSheetMapper.toEntity(dto);
		if (goalSheet.getTemplateCode() == null) {
			goalSheet.setTemplateCode("STANDARD");
		}
		goalSheet.setTotalWeightage(null);
		goalSheet.setCreatedBy(GetCurrentUserUtil.getCurrentUsername());

		boolean corporateScorecard = isCorporateScorecard(goalSheet.getTemplateCode());
		Employee employee = null;
		boolean executiveSetterManaged = false;
		if (corporateScorecard) {
			goalSheet.setEmployeeId(null);
		} else if (dto.getEmployeeId() != null) {
			employee = findGoalSheetEmployee(dto.getEmployeeId());
			goalSheet.setEmployeeId(employee.getId());
			executiveSetterManaged = executiveGoalSheetSetterService.canSetForUsername(
					GetCurrentUserUtil.getCurrentUsername(), employee);
		} else {
			throw new IllegalArgumentException("Select an employee for the goal sheet.");
		}
		goalSheet.setExecutiveSetterManaged(executiveSetterManaged);

		if (dto.getPerformanceCycleId() != null) {
			PerformanceCycle cycle = performanceCycleRepository.findById(dto.getPerformanceCycleId())
					.orElseThrow(() -> new RuntimeException(
							"Performance cycle not found with ID: " + dto.getPerformanceCycleId()));
			goalSheet.setPerformanceCycleId(cycle.getId());
		}

		if (corporateScorecard && dto.getSupervisorId() != null) {
			Employee supervisor = employeeRepository.findById(dto.getSupervisorId())
					.orElseThrow(() -> new IllegalArgumentException("Select a valid supervisor."));
			goalSheet.setSupervisorId(supervisor.getId());
		} else if (!corporateScorecard) {
			Employee authority = executiveSetterManaged
					? approvalRoutingService.getInitialAuthority(employee, true)
					: approvalRoutingService.getInitialAuthority(employee);
			goalSheet.setSupervisorId(authority == null ? null : authority.getId());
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
		if (!savedGoalSheet.isExecutiveSetterManaged()) {
			notifyEmployee(savedGoalSheet.getSupervisorId(), "GOAL_APPROVAL", "Goal sheet assigned",
					"Goal sheet " + savedGoalSheet.getSheetTitle() + " is ready for supervisor review.",
					"/goal-sheets/all");
		}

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
	public int cascadeToDirectReports(Long goalSheetId) {
		GoalSheet source = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		ensureGoalSheetEditable(source);
		if (source.getSupervisorId() == null) {
			throw new IllegalStateException("Assign a supervisor before cascading this goal sheet.");
		}
		List<Goal> sourceGoals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(goalSheetId);
		if (sourceGoals.isEmpty()) {
			throw new IllegalStateException("Add at least one goal before cascading the sheet.");
		}
		List<Employee> eligibleReports = isCorporateScorecard(source.getTemplateCode())
				? employeeRepository.findByManagerId(source.getSupervisorId())
				: approvalRoutingService.getDirectReports(source.getSupervisorId());
		List<Employee> directReports = eligibleReports.stream()
				.filter(employee -> !employee.getId().equals(source.getEmployeeId()))
				.filter(employee -> goalSheetRepository
						.findByEmployeeIdAndPerformanceCycleId(employee.getId(), source.getPerformanceCycleId())
						.isEmpty())
				.toList();
		if (directReports.isEmpty()) {
			throw new IllegalStateException(
					"There are no eligible direct reports without a goal sheet in this performance cycle.");
		}

		for (Employee employee : directReports) {
			GoalSheet copy = new GoalSheet();
			copy.setSheetCode("GSC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
			copy.setSheetTitle(source.getSheetTitle());
			copy.setEmployeeId(employee.getId());
			copy.setPerformanceCycleId(source.getPerformanceCycleId());
			copy.setSupervisorId(source.getSupervisorId());
			copy.setStatus(ApplicationStatus.DRAFT);
			copy.setCreatedBy(GetCurrentUserUtil.getCurrentUsername());
			copy.setFinalDeadline(source.getFinalDeadline());
			copy.setActive(true);
			GoalSheet savedCopy = goalSheetRepository.save(copy);
			for (Goal original : sourceGoals) {
				Goal goal = new Goal();
				goal.setGoalCode("GOAL-CASC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
				goal.setGoalTitle(original.getGoalTitle());
				goal.setDescription(original.getDescription());
				goal.setGoalSheetId(savedCopy.getId());
				goal.setWeightage(original.getWeightage());
				goal.setTarget(original.getTarget());
				goal.setMeasures(original.getMeasures());
				goal.setActualValueMinimum(original.getActualValueMinimum());
				goal.setActualValueMaximum(original.getActualValueMaximum());
				goal.setRatingGuideline(original.getRatingGuideline());
				goal.setRating1Description(original.getRating1Description());
				goal.setRating2Description(original.getRating2Description());
				goal.setRating3Description(original.getRating3Description());
				goal.setRating4Description(original.getRating4Description());
				goal.setRating5Description(original.getRating5Description());
				goal.setDeadline(original.getDeadline());
				goal.setRemarks(original.getRemarks());
				goal.setStatus(com.pms.system.enums.KpiStatus.DRAFT);
				goal.setProgressPercentage(0.0);
				goal.setActive(true);
				goalRepository.save(goal);
			}
			notifyEmployee(employee.getId(), "GOAL_APPROVAL", "Goal sheet assigned",
					"Goal sheet " + savedCopy.getSheetTitle() + " is ready for review.", "/goal-sheets/all");
		}
		return directReports.size();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getAllGoalSheets() {
		List<GoalSheet> goalSheets = goalSheetRepository.findAll();
		List<Long> employeeIds = goalSheets.stream()
				.map(GoalSheet::getEmployeeId)
				.filter(employeeId -> employeeId != null)
				.distinct()
				.toList();
		Map<Long, Employee> employeesById = new HashMap<>();
		employeeRepository.findAllById(employeeIds)
				.forEach(employee -> employeesById.put(employee.getId(), employee));

		return goalSheets.stream().map(goalSheet -> {
			GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
			Employee employee = employeesById.get(goalSheet.getEmployeeId());
			if (employee != null) {
				dto.setEmployeeCode(employee.getEmployeeCode());
			}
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
		if (goalSheet.getCorporateResultsApprovedAt() != null
				&& goalSheet.getCorporateResultsApprovedBy() != null) {
			dto.setApprovedBy(goalSheet.getCorporateResultsApprovedBy());
		}
		if (goalSheet.getApprovedAt() != null) {
			auditLogService.getByEntityTypeAndEntityId(AuditEntityType.GOAL_SHEET, id).stream()
					.filter(audit -> audit.getActionType() == AuditActionType.APPROVED)
					.map(AuditLogDTO::getUsername)
					.filter(username -> username != null && !username.isBlank())
					.findFirst()
					.ifPresent(dto::setApprovedBy);
		}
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
		validateTemplateCode(dto.getTemplateCode());

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		ensureGoalSheetEditable(goalSheet);

		if (dto.getSheetCode() != null && !dto.getSheetCode().equalsIgnoreCase(goalSheet.getSheetCode())) {
			if (goalSheetRepository.existsBySheetCode(dto.getSheetCode())) {
				throw new RuntimeException("Goal sheet code already exists: " + dto.getSheetCode());
			}
		}

		boolean corporateScorecard = isCorporateScorecard(dto.getTemplateCode());
		if (corporateScorecard) {
			goalSheet.setEmployeeId(null);
		} else if (dto.getEmployeeId() != null) {
			Employee employee = findGoalSheetEmployee(dto.getEmployeeId());
			goalSheet.setEmployeeId(employee.getId());
		} else {
			throw new IllegalArgumentException("Select an employee for the goal sheet.");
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
		if (corporateScorecard) {
			goalSheet.setEmployeeId(null);
		} else {
			Employee employee = employeeRepository.findById(goalSheet.getEmployeeId())
					.orElseThrow(() -> new IllegalArgumentException("Select a valid employee."));
			Employee authority = goalSheet.isExecutiveSetterManaged()
					? approvalRoutingService.getInitialAuthority(employee, true)
					: approvalRoutingService.getInitialAuthority(employee);
			goalSheet.setSupervisorId(authority == null ? null : authority.getId());
		}
		goalSheet.setTotalWeightage(null);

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

	private static void validateTemplateCode(String templateCode) {
		if (templateCode != null
				&& !templateCode.equals("STANDARD")
				&& !templateCode.equals("CorporateScorecard_Assessment")) {
			throw new IllegalArgumentException("Select a valid goalsheet template.");
		}
	}

	private static boolean isCorporateScorecard(String templateCode) {
		return "CorporateScorecard_Assessment".equals(templateCode);
	}

	@Override
	public void saveGoalSheetDraft(Long id) {
		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		if (goalSheet.getStatus() != ApplicationStatus.DRAFT
				&& goalSheet.getStatus() != ApplicationStatus.REVISION_REQUESTED) {
			throw new IllegalStateException("Goal sheet can only be saved as draft while it is draft or revision requested.");
		}

		notifyEmployee(goalSheet.getSupervisorId(), "GOAL_APPROVAL", "Goal sheet saved as draft",
				"Goal sheet " + goalSheet.getSheetTitle() + " has been saved as a draft.",
				"/goal-sheets/all");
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
			throw new IllegalStateException("Add at least one goal before submitting the goal sheet.");
		}
		boolean corporateScorecard = isCorporateScorecard(goalSheet.getTemplateCode());
		if (corporateScorecard) {
			validateCorporateScorecard(goals);
		}
		BigDecimal totalWeightage = GoalSheetWeightageValidator.requireOneHundredPercent(goals);
		if (!corporateScorecard) {
			Employee subject = employeeRepository.findById(goalSheet.getEmployeeId())
					.orElseThrow(() -> new IllegalStateException("The assigned employee could not be found."));
			Employee authority = goalSheet.isExecutiveSetterManaged()
					? approvalRoutingService.getInitialAuthority(subject, true)
					: approvalRoutingService.getInitialAuthority(subject);
			goalSheet.setSupervisorId(authority == null ? null : authority.getId());
			if (goalSheet.isExecutiveSetterManaged() && authority == null) {
				throw new IllegalStateException("No reporting authority is assigned in tbl_employee for this executive.");
			}
			goalSheet.setApprovedAt(null);
			goalSheet.setApprovedBy(null);
		}

		ApplicationStatus previousStatus = goalSheet.getStatus();
		goalSheet.setTotalWeightage(totalWeightage.doubleValue());
		goalSheet.setStatus(ApplicationStatus.SUBMITTED);
		goalSheet.setSubmittedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.SUBMITTED, previousStatus.name(),
				goalSheet.getStatus().name(), goalSheet.isExecutiveSetterManaged()
						? "Goal sheet sent to the executive for objective review."
						: "Goal sheet submitted for supervisor review.");
		if (goalSheet.isExecutiveSetterManaged()) {
			notifyEmployee(goalSheet.getEmployeeId(), "GOAL_APPROVAL", "Goal sheet ready for your review",
					"Your goal sheet " + goalSheet.getSheetTitle()
							+ " is ready. Review and accept each objective to begin your self-assessment.",
					"/goal-sheets/all");
		} else {
			notifyEmployee(goalSheet.getSupervisorId(), "GOAL_APPROVAL", "Goal sheet approval required",
					"Goal sheet " + goalSheet.getSheetTitle() + " is waiting for your review.", "/goal-sheets/all");
		}

		log.info("Goal sheet submitted successfully. ID: {}", id);
	}

	private void validateCorporateScorecard(List<Goal> goals) {
		List<Goal> activeGoals = goals.stream()
				.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
				.toList();
		if (activeGoals.stream().anyMatch(goal -> goal.getTarget() == null || goal.getTarget().isBlank())) {
			throw new IllegalStateException("Every corporate KPI must have a target.");
		}
	}

	@Override
	public void submitCorporateScorecardResults(Long id) {
		GoalSheet goalSheet = getCorporateScorecard(id);
		if (goalSheet.getStatus() != ApplicationStatus.ACCEPTED
				&& goalSheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
			throw new IllegalStateException("Corporate scorecard results can only be submitted after the scorecard is accepted.");
		}
		if (goalSheet.getCorporateResultsSubmittedAt() != null
				|| goalSheet.getCorporateResultsApprovedAt() != null) {
			throw new IllegalStateException("Corporate scorecard results have already been submitted for Board review.");
		}
		requireAcceptedCorporateScorecard(goalSheet);
		List<Goal> goals = getValidatedCorporateResults(goalSheet);
		goalSheet.setCorporateResultsSubmittedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.SUBMITTED, "RESULTS_DRAFT", "RESULTS_SUBMITTED",
				"Corporate Scorecard results submitted for Board review (" + goals.size() + " active KPIs).");
	}

	@Override
	public void approveCorporateScorecardResults(Long id, String comments) {
		GoalSheet goalSheet = getCorporateScorecard(id);
		if (goalSheet.getCorporateResultsSubmittedAt() == null) {
			throw new IllegalStateException("Corporate scorecard results must be submitted before Board approval.");
		}
		if (goalSheet.getCorporateResultsApprovedAt() != null) {
			throw new IllegalStateException("Corporate scorecard results have already been approved.");
		}
		requireAcceptedCorporateScorecard(goalSheet);
		if (comments != null && comments.length() > 1000) {
			throw new IllegalArgumentException("Approval comments must be 1,000 characters or fewer.");
		}
		List<Goal> goals = getValidatedCorporateResults(goalSheet);
		BigDecimal score = calculateCorporateResultsScore(goals);
		goalSheet.setCorporateResultsApprovedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		String approvedBy = GetCurrentUserUtil.getCurrentUsername();
		goalSheet.setCorporateResultsApprovedBy(approvedBy);
		goalSheet.setApprovedBy(approvedBy);
		goalSheet.setCorporateResultsScore(score);
		goalSheet.setCorporateResultsApprovalComments(comments == null || comments.isBlank() ? null : comments.trim());
		goalSheet.setStatus(ApplicationStatus.APPROVED);
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.UPDATED, null, score.toPlainString(),
				"Calculated and recorded the weighted Corporate Scorecard result at Board approval.");
		recordGoalSheetChange(goalSheet, AuditActionType.APPROVED, "RESULTS_SUBMITTED", "RESULTS_APPROVED",
				"Board approved Corporate Scorecard results (" + goals.size() + " active KPIs).");
	}

	@Override
	public void reopenCorporateScorecard(Long id, String reason) {
		GoalSheet goalSheet = getCorporateScorecard(id);
		if (reason == null || reason.isBlank()) {
			throw new IllegalArgumentException("A reason is required to reopen an approved Corporate Scorecard.");
		}
		if (reason.length() > 1000) {
			throw new IllegalArgumentException("The reopening reason must be 1,000 characters or fewer.");
		}
		if (goalSheet.getApprovedAt() == null
				|| (goalSheet.getStatus() != ApplicationStatus.APPROVED
						&& goalSheet.getStatus() != ApplicationStatus.ACCEPTED
						&& goalSheet.getStatus() != ApplicationStatus.IN_PROGRESS
						&& goalSheet.getStatus() != ApplicationStatus.COMPLETED)) {
			throw new IllegalStateException("Only an approved Corporate Scorecard can be reopened.");
		}

		List<Goal> goals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(id);
		if (goals.isEmpty()) {
			throw new IllegalStateException("The approved Corporate Scorecard has no KPIs to reopen.");
		}
		for (Goal goal : goals) {
			String oldResults = "actual=" + goal.getActualValue()
					+ "; evidence=" + goal.getCompletionEvidence()
					+ "; score=" + goal.getManualScore();
			if (goal.getActualValue() != null || goal.getCompletionEvidence() != null
					|| goal.getManualScore() != null || goal.getRatingScaleId() != null) {
				recordGoalSheetChange(goalSheet, AuditActionType.UPDATED, oldResults, null,
						"Cleared results for KPI " + goal.getId() + " because the Corporate Scorecard was reopened.");
			}
			goal.setActualValue(null);
			goal.setCompletionEvidence(null);
			goal.setManualScore(null);
			goal.setRatingScaleId(null);
			goal.setStatus(com.pms.system.enums.KpiStatus.DRAFT);
			goal.setEmployeeReviewStatus(com.pms.system.enums.GoalReviewStatus.PENDING);
			goal.setEmployeeReviewComments(null);
			goal.setEmployeeReviewedAt(null);
		}
		goalRepository.saveAll(goals);

		ApplicationStatus previousStatus = goalSheet.getStatus();
		goalSheet.setStatus(ApplicationStatus.REVISION_REQUESTED);
		goalSheet.setSubmittedAt(null);
		goalSheet.setApprovedAt(null);
		goalSheet.setApprovedBy(null);
		goalSheet.setRevisionRequestedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		goalSheet.setCorporateResultsSubmittedAt(null);
		goalSheet.setCorporateResultsApprovedAt(null);
		goalSheet.setCorporateResultsApprovedBy(null);
		goalSheet.setCorporateResultsScore(null);
		goalSheet.setCorporateResultsApprovalComments(null);
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.RETURNED, previousStatus.name(),
				goalSheet.getStatus().name(), "Corporate Scorecard reopened by Board: " + reason.trim());
	}

	private GoalSheet getCorporateScorecard(Long id) {
		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		if (!isCorporateScorecard(goalSheet.getTemplateCode())) {
			throw new IllegalArgumentException("This action is only available for Corporate Scorecards.");
		}
		return goalSheet;
	}

	private void requireAcceptedCorporateScorecard(GoalSheet goalSheet) {
		if (goalSheet.getStatus() != ApplicationStatus.ACCEPTED
				&& goalSheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
			throw new IllegalStateException("Corporate scorecard results can only be reviewed after the scorecard is accepted.");
		}
	}

	private List<Goal> getValidatedCorporateResults(GoalSheet goalSheet) {
		List<Goal> activeGoals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(goalSheet.getId()).stream()
				.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
				.toList();
		if (activeGoals.isEmpty()) {
			throw new IllegalStateException("The Corporate Scorecard has no active KPIs to submit.");
		}
		GoalSheetWeightageValidator.requireOneHundredPercent(activeGoals);
		for (Goal goal : activeGoals) {
			if (goal.getActualValue() == null || goal.getActualValue().isBlank()) {
				throw new IllegalStateException("Every active KPI must have a recorded actual result before submission.");
			}
			if (goal.getManualScore() == null || goal.getManualScore().compareTo(BigDecimal.ONE) < 0
					|| goal.getManualScore().compareTo(BigDecimal.valueOf(5)) > 0
					|| goal.getManualScore().scale() > 2) {
				throw new IllegalStateException("Every active KPI must have a manual score from 1 to 5 before submission.");
			}
		}
		return activeGoals;
	}

	private BigDecimal calculateCorporateResultsScore(List<Goal> goals) {
		return goals.stream()
				.map(goal -> goal.getManualScore()
						.multiply(BigDecimal.valueOf(goal.getWeightage()))
						.divide(BigDecimal.valueOf(100), 8, java.math.RoundingMode.HALF_UP))
				.reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(2, java.math.RoundingMode.HALF_UP);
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
		if (goalSheet.isExecutiveSetterManaged()) {
			goals.stream().filter(goal -> !Boolean.FALSE.equals(goal.getActive())).forEach(goal -> {
				goal.setEmployeeReviewStatus(com.pms.system.enums.GoalReviewStatus.PENDING);
				goal.setEmployeeReviewComments(null);
				goal.setEmployeeReviewedAt(null);
			});
			goalRepository.saveAll(goals);
		}
		ApplicationStatus previousStatus = goalSheet.getStatus();
		goalSheet.setStatus(ApplicationStatus.DRAFT);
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
		boolean corporateScorecard = isCorporateScorecard(goalSheet.getTemplateCode());
		goalSheet.setSupervisorComments(comments);
		if (!corporateScorecard) {
			Employee subject = employeeRepository.findById(goalSheet.getEmployeeId())
					.orElseThrow(() -> new IllegalStateException("The assigned employee could not be found."));
			Employee nextAuthority = goalSheet.isExecutiveSetterManaged()
					? approvalRoutingService.getNextAuthority(subject, goalSheet.getSupervisorId(), true)
					: approvalRoutingService.getNextAuthority(subject, goalSheet.getSupervisorId());
			if (nextAuthority != null) {
				Long previousAuthorityId = goalSheet.getSupervisorId();
				goalSheet.setSupervisorId(nextAuthority.getId());
				goalSheetRepository.save(goalSheet);
				recordGoalSheetChange(goalSheet, AuditActionType.APPROVED, previousStatus.name(),
						goalSheet.getStatus().name(), "Reporting authority approved the goal sheet and routed it to "
								+ nextAuthority.getEmployeeName() + ".");
				notifyEmployee(nextAuthority.getId(), "GOAL_APPROVAL", "Goal sheet approval required",
						"Goal sheet " + goalSheet.getSheetTitle() + " is waiting for your review.",
						"/goal-sheets/all");
				log.info("Goal sheet ID {} routed from approver {} to approver {}",
						id, previousAuthorityId, nextAuthority.getId());
				return;
			}
		}
		goalSheet.setStatus(corporateScorecard ? ApplicationStatus.ACCEPTED : ApplicationStatus.APPROVED);
		goalSheet.setApprovedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		goalSheet.setApprovedBy(GetCurrentUserUtil.getCurrentUsername());
		if (corporateScorecard) {
			List<Goal> goals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(id);
			goals.stream().filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
					.forEach(goal -> goal.setStatus(com.pms.system.enums.KpiStatus.IN_PROGRESS));
			goalRepository.saveAll(goals);
		}
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.APPROVED, previousStatus.name(),
				goalSheet.getStatus().name(), corporateScorecard
						? "Board approved the Corporate Scorecard and opened it for results tracking."
						: "Supervisor approved the goal sheet.");
		notifyEmployee(goalSheet.getEmployeeId(), "GOAL_APPROVAL", "Goal sheet approved",
				"Goal sheet " + goalSheet.getSheetTitle() + " was approved. Please review and accept it.",
				"/goal-sheets/all");

		log.info("Goal sheet approved successfully. ID: {}", id);
	}

	@Override
	public void approveAppraisalStep(Long id, String comments, String approverUsername) {
		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		if (isCorporateScorecard(goalSheet.getTemplateCode())) {
			throw new IllegalStateException("Corporate Scorecards do not use appraisal-stage approvals.");
		}
		if (goalSheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
			throw new IllegalStateException("Only a goal sheet in appraisal can be approved.");
		}
		List<Goal> goals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(id);
		if (goals.isEmpty()) {
			throw new IllegalStateException("Add at least one goal before approving this appraisal step.");
		}

		Employee subject = employeeRepository.findById(goalSheet.getEmployeeId())
				.orElseThrow(() -> new IllegalStateException("The assigned employee could not be found."));
		if (GoalSheetApprovalPolicy.isChiefExecutive(subject) && !goalSheet.isExecutiveSetterManaged()) {
			if (goalSheet.getSupervisorId() != null || goals.stream().anyMatch(goal ->
					goal.getAssignedEmployeeId() == null || goal.getRatingScaleId() == null)) {
				throw new IllegalStateException(
						"The CEO's appraisal can only be finalized by the Board after all assigned appraisers rate every goal.");
			}
			completeAppraisal(goalSheet, approverUsername, comments,
					"Board approved the CEO's completed appraisal.");
			notifyEmployee(goalSheet.getEmployeeId(), "GOAL_APPROVAL", "Goal sheet appraisal approved",
					"The Board approved the appraisal for " + goalSheet.getSheetTitle() + ".",
					"/goal-sheets/all");
			return;
		}

		if (goalSheet.getSupervisorId() == null || approverUsername == null || approverUsername.isBlank()) {
			throw new IllegalStateException("A current reporting authority is required to approve this appraisal step.");
		}
		String normalizedUsername = approverUsername.trim().toUpperCase(Locale.ROOT);
		if (goals.stream().anyMatch(goal -> goal.getId() == null
				|| !goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(goal.getId(), normalizedUsername))) {
			throw new IllegalStateException(
					"Rate every goal in this step before approving and forwarding the appraisal.");
		}

		ApplicationStatus previousStatus = goalSheet.getStatus();
		goalSheet.setSupervisorComments(comments);
		Employee nextAuthority = goalSheet.isExecutiveSetterManaged()
				? approvalRoutingService.getNextAuthority(subject, goalSheet.getSupervisorId(), true)
				: approvalRoutingService.getNextAuthority(subject, goalSheet.getSupervisorId());
		if (nextAuthority != null) {
			Long currentAuthorityId = goalSheet.getSupervisorId();
			goalSheet.setSupervisorId(nextAuthority.getId());
			goalSheetRepository.save(goalSheet);
			recordGoalSheetChange(goalSheet, AuditActionType.APPROVED, previousStatus.name(),
					goalSheet.getStatus().name(), "Reporting authority approved the appraisal step and routed it to "
							+ nextAuthority.getEmployeeName() + ".");
			notifyEmployee(nextAuthority.getId(), "GOAL_APPROVAL", "Goal sheet appraisal approval required",
					"Goal sheet " + goalSheet.getSheetTitle()
							+ " is waiting for your appraisal rating and approval.",
					"/goal-sheets/all");
			log.info("Goal sheet appraisal ID {} routed from authority {} to authority {}",
					id, currentAuthorityId, nextAuthority.getId());
			return;
		}

		completeAppraisal(goalSheet, approverUsername, comments,
				"Final reporting authority approved the completed appraisal.");
		notifyEmployee(goalSheet.getEmployeeId(), "GOAL_APPROVAL", "Goal sheet appraisal approved",
				"The reporting hierarchy approved the appraisal for " + goalSheet.getSheetTitle() + ".",
				"/goal-sheets/all");
		log.info("Final appraisal step approved for goal sheet ID: {}", id);
	}

	private void completeAppraisal(GoalSheet goalSheet, String approverUsername, String comments, String auditMessage) {
		ApplicationStatus previousStatus = goalSheet.getStatus();
		goalSheet.setStatus(ApplicationStatus.COMPLETED);
		goalSheet.setSupervisorComments(comments);
		goalSheet.setApprovedBy(approverUsername == null || approverUsername.isBlank()
				? GetCurrentUserUtil.getCurrentUsername() : approverUsername.trim());
		goalSheet.setApprovedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		goalSheetRepository.save(goalSheet);
		recordGoalSheetChange(goalSheet, AuditActionType.APPROVED, previousStatus.name(),
				goalSheet.getStatus().name(), auditMessage);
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
		goalSheet.setRevisionRequestedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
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
			if (goalSheet.isExecutiveSetterManaged()) {
				notifyGoalSheetCreator(goalSheet, "Goal sheet revision requested",
						"The executive returned " + goalSheet.getSheetTitle()
								+ " for revision: " + comments.trim(),
						"/goal-sheets/edit/" + goalSheet.getId() + "?tab=goals");
			} else {
				notifyEmployee(goalSheet.getSupervisorId(), "GOAL_REVISION", "Goal sheet revision requested",
						"The employee returned " + goalSheet.getSheetTitle() + " for revision: " + comments.trim(),
						"/goal-sheets/edit/" + goalSheet.getId() + "?tab=goals");
			}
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
			throw new IllegalStateException("Add at least one goal before accepting the goal sheet.");
		}
		GoalSheetWeightageValidator.requireOneHundredPercent(goals);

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

	private Employee findGoalSheetEmployee(Long employeeId) {
		return employeeRepository.findById(employeeId)
				.orElseThrow(() -> new IllegalArgumentException("Select a valid employee."));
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

	private void notifyGoalSheetCreator(GoalSheet goalSheet, String subject, String message, String link) {
		String creatorLogin = goalSheet.getCreatedBy();
		if (creatorLogin == null || creatorLogin.isBlank()) {
			log.warn("Cannot notify setter for goal sheet {} because the creator is not recorded.", goalSheet.getId());
			return;
		}
		Employee creator = userRepository.findByUsername(creatorLogin)
				.flatMap(user -> EmployeeIdentityResolver.resolve(employeeRepository, creatorLogin,
						user.getEmailAddress()))
				.orElse(null);
		if (creator == null) {
			log.warn("Cannot notify setter {} for goal sheet {} because no employee profile is linked.",
					creatorLogin, goalSheet.getId());
			return;
		}
		notifyEmployee(creator.getId(), "GOAL_REVISION", subject, message, link);
	}
}
