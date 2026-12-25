package com.pms.system.goal.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.employee.EmployeeIdentityResolver;
import com.pms.system.goalsheet.GoalAppraiserEligibility;
import com.pms.system.goalsheet.GoalSheetApprovalPolicy;
import com.pms.system.goalsheet.GoalSheetApprovalRoutingService;
import com.pms.system.goalsheet.GoalRatingWindowPolicy;
import com.pms.system.goalsheet.MidYearReviewWindowPolicy;
import com.pms.system.goalsheet.GoalSheetWeightageValidator;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.GoalReviewStatus;
import com.pms.system.enums.KpiStatus;
import com.pms.system.goal.service.GoalService;
import com.pms.system.goal.service.GoalAchievementCalculator;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.BscPerspectiveDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalRatingSubmission;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.Task;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.entity.StrategicObjective;
import com.pms.system.pms.entity.Okr;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.user.entity.User;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.mapper.GoalMapper;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalRatingSubmissionRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.TaskRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;
import com.pms.system.pms.repository.OkrRepository;
import com.pms.system.pms.repository.BscPerspectiveRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.util.GetCurrentUserUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class GoalServiceImpl implements GoalService {

	private final GoalRepository goalRepository;
	private final GoalSheetApprovalRoutingService approvalRoutingService;
	private final GoalRatingSubmissionRepository goalRatingSubmissionRepository;

	private final GoalSheetRepository goalSheetRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final TaskRepository taskRepository;
	private final EmployeeRepository employeeRepository;
	private final RatingScaleRepository ratingScaleRepository;
	private final StrategicObjectiveRepository strategicObjectiveRepository;
	private final OkrRepository okrRepository;
	private final BscPerspectiveRepository bscPerspectiveRepository;

	private final GoalMapper goalMapper;
	private final AuditLogService auditLogService;
	private final UserRepository userRepository;
	private final NotificationService notificationService;

	private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

	@Override
	@Transactional(readOnly = true)
	public String getNextGoalCode() {
		int year = LocalDate.now(com.pms.system.util.DateUtil.APPLICATION_ZONE).getYear();
		String prefix = "GOAL-" + year;
		long highestSequence = goalRepository.findByGoalCodeStartingWith(prefix).stream()
				.map(Goal::getGoalCode)
				.map(code -> code.substring(prefix.length()))
				.filter(sequence -> sequence.matches("\\d{3,}"))
				.mapToLong(Long::parseLong)
				.max()
				.orElse(0L);
		return String.format(Locale.ROOT, "%s%03d", prefix, highestSequence + 1);
	}

	@Override
	public GoalDTO createGoal(GoalDTO dto) {

		String goalCode = getNextGoalCode();
		log.info("Creating goal: {}", goalCode);
		dto.setGoalCode(goalCode);
		if (dto.getGoalSheetId() == null) {
			throw new IllegalArgumentException("Select a goal sheet for this goal.");
		}
		dto.setCalculationMethod(normalizeCalculationMethod(dto.getCalculationMethod()));
		validateGoalSheetEntry(dto);

		Goal goal = goalMapper.toEntity(dto);

		GoalSheet goalSheet = requireEditableGoalSheet(dto.getGoalSheetId());
		goal.setGoalSheetId(goalSheet.getId());
		validateAppraiserAssignment(goalSheet, dto);
		boolean midYearReview = isMidYearReview(goalSheet);
		if (midYearReview) {
			goal.setEmployeeReviewStatus(GoalReviewStatus.PENDING);
		}

		if (goal.getProgressPercentage() == null) {
			goal.setProgressPercentage(0.0);
		}

		Goal savedGoal = goalRepository.save(goal);
		if (midYearReview) {
			reopenGoalSheetForObjectiveReview(goalSheet);
		}

		log.info("Goal created successfully. ID: {}", savedGoal.getId());

		GoalDTO resultDto = goalMapper.toDTO(savedGoal);
		if (savedGoal.getGoalSheetId() != null) {
			goalSheetRepository.findById(savedGoal.getGoalSheetId()).ifPresent(sheet -> {
				resultDto.setGoalSheetTitle(sheet.getSheetTitle());
			});
		}
		return resultDto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getAllGoals() {
		return goalRepository.findAll().stream().map(goal -> {
			GoalDTO dto = goalMapper.toDTO(goal);
			populateDisplayNames(goal, dto);
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<BscPerspectiveDTO> getActiveBscPerspectives() {
		return bscPerspectiveRepository.findByActiveTrueOrderByDisplayOrderAsc().stream()
		.map(perspective -> BscPerspectiveDTO.builder()
				.id(perspective.getId())
				.perspectiveName(perspective.getPerspectiveName())
				.build())
		.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getActiveGoals() {
		return goalRepository.findByActiveTrueOrderByGoalTitleAsc().stream().map(goal -> {
			GoalDTO dto = goalMapper.toDTO(goal);
			populateDisplayNames(goal, dto);
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public GoalDTO getGoalById(Long id) {
		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));
		GoalDTO dto = goalMapper.toDTO(goal);
		populateDisplayNames(goal, dto);
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public GoalDTO getGoalByCode(String goalCode) {
		Goal goal = goalRepository.findByGoalCode(goalCode)
				.orElseThrow(() -> new RuntimeException("Goal not found with code: " + goalCode));
		GoalDTO dto = goalMapper.toDTO(goal);
		populateDisplayNames(goal, dto);
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getByGoalSheetId(Long goalSheetId) {
		boolean corporateScorecard = goalSheetRepository.findById(goalSheetId)
				.map(sheet -> "CorporateScorecard_Assessment".equals(sheet.getTemplateCode()))
				.orElse(false);
		return goalRepository.findAllForGoalSheet(goalSheetId).stream()
				.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
				.map(goal -> {
			GoalDTO dto = goalMapper.toDTO(goal);
			populateWeightageBreakdown(goal, dto);
			populateDisplayNames(goal, dto, corporateScorecard);
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getByStrategicObjectiveId(Long strategicObjectiveId) {
		return goalRepository.findByStrategicObjectiveIdOrderByGoalTitleAsc(strategicObjectiveId).stream()
				.map(goal -> {
					GoalDTO dto = goalMapper.toDTO(goal);
					populateDisplayNames(goal, dto);
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getByOkrId(Long okrId) {
		return goalRepository.findByOkrIdOrderByGoalTitleAsc(okrId).stream().map(goal -> {
			GoalDTO dto = goalMapper.toDTO(goal);
			populateDisplayNames(goal, dto);
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getByBscPerspectiveId(Long bscPerspectiveId) {
		return goalRepository.findByBscPerspectiveIdOrderByGoalTitleAsc(bscPerspectiveId).stream()
				.map(goal -> {
					GoalDTO dto = goalMapper.toDTO(goal);
					populateDisplayNames(goal, dto);
					return dto;
				}).toList();
	}

	private void populateDisplayNames(Goal goal, GoalDTO dto) {
		populateDisplayNames(goal, dto, false);
	}

	private void populateDisplayNames(Goal goal, GoalDTO dto, boolean corporateScorecard) {
		if (goal.getGoalSheetId() != null) {
			goalSheetRepository.findById(goal.getGoalSheetId()).ifPresent(sheet -> {
				dto.setGoalSheetTitle(sheet.getSheetTitle());
			});
		}
		if (goal.getStrategicObjectiveId() != null) {
			strategicObjectiveRepository.findById(goal.getStrategicObjectiveId()).ifPresent(objective -> {
				dto.setStrategicObjectiveName(objective.getObjectiveName());
			});
		}
		if (goal.getOkrId() != null) {
			okrRepository.findById(goal.getOkrId()).ifPresent(okr -> {
				dto.setOkrName(okr.getObjective());
			});
		}
		if (goal.getBscPerspectiveId() != null) {
			bscPerspectiveRepository.findById(goal.getBscPerspectiveId()).ifPresent(perspective -> {
				dto.setBscPerspectiveName(perspective.getPerspectiveName());
			});
		}
		if (goal.getAssignedEmployeeId() != null) {
			employeeRepository.findById(goal.getAssignedEmployeeId())
					.ifPresent(employee -> dto.setAssignedEmployeeName(employee.getEmployeeName()));
		}
		if (corporateScorecard) {
			dto.setAchievementPercentage(
					GoalAchievementCalculator.calculatePercentage(goal.getTarget(), goal.getActualValue()));
		}
		if (corporateScorecard && goal.getManualScore() != null) {
			dto.setRatingDone(goal.getManualScore().stripTrailingZeros().toPlainString());
			if (goal.getWeightage() != null) {
				dto.setWeightedScore(goal.getManualScore()
						.multiply(BigDecimal.valueOf(goal.getWeightage()))
						.divide(BigDecimal.valueOf(100), 8, java.math.RoundingMode.HALF_UP)
						.doubleValue());
			}
		} else if (!corporateScorecard && goal.getRatingScaleId() != null) {
			ratingScaleRepository.findById(goal.getRatingScaleId())
					.ifPresent(scale -> {
						dto.setRatingGuideline(formatRatingGuideline(scale));
						dto.setRatingDone(formatGoalRating(scale, goal));
						if (goal.getWeightage() != null && scale.getRatingValue() != null) {
							double weight = goal.getWeightage() > 1.0
									? goal.getWeightage() / 100.0
									: goal.getWeightage();
							dto.setWeightedScore(weight * scale.getRatingValue());
						}
					});
		}
		if (goal.getSelfRatingScaleId() != null) {
			ratingScaleRepository.findById(goal.getSelfRatingScaleId())
					.ifPresent(scale -> dto.setSelfRatingDone(formatGoalRating(scale, goal)));
		}
	}

	private BigDecimal parseNumericResult(String value) {
		return GoalAchievementCalculator.parseNumericResult(value);
	}

	private String formatGoalRating(RatingScale scale, Goal goal) {
		Double value = scale.getRatingValue();
		if (value == null) {
			return "";
		}
		String description = switch (value.intValue()) {
			case 1 -> goal.getRating1Description();
			case 2 -> goal.getRating2Description();
			case 3 -> goal.getRating3Description();
			case 4 -> goal.getRating4Description();
			case 5 -> goal.getRating5Description();
			default -> null;
		};
		String rating = String.format(Locale.ROOT, "%.0f", value);
		return description == null || description.isBlank() ? rating : rating + " - " + description;
	}

	@Override
	public GoalDTO updateGoal(Long id, GoalDTO dto) {
		log.info("Updating goal ID: {}", id);

		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));
		GoalSheet goalSheet = requireEditableGoalSheet(goal.getGoalSheetId());
		boolean midYearReview = isMidYearReview(goalSheet);
		if (goal.getEmployeeReviewStatus() == GoalReviewStatus.ACCEPTED && !midYearReview) {
			throw new IllegalStateException("An objective accepted by the employee is locked.");
		}
		if (midYearReview) {
			capturePreviousGoalVersion(goal);
		}
		if (dto.getGoalCode() != null && !dto.getGoalCode().equalsIgnoreCase(goal.getGoalCode())) {
			if (goalRepository.existsByGoalCode(dto.getGoalCode())) {
				throw new RuntimeException("Goal code already exists: " + dto.getGoalCode());
			}
		}

		if (dto.getGoalSheetId() != null) {
			goalSheet = requireEditableGoalSheet(dto.getGoalSheetId());
			goal.setGoalSheetId(goalSheet.getId());
		}
		dto.setBscPerspectiveId(goal.getBscPerspectiveId());
		dto.setStrategicObjectiveId(goal.getStrategicObjectiveId());
		dto.setOkrId(goal.getOkrId());
		requireActiveBscPerspective(dto.getBscPerspectiveId());
		validateGoalSheetEntry(dto);
		preserveAssignedAppraiser(goalSheet, goal, dto);
		validateAppraiserAssignment(goalSheet, dto);

		if (dto.getDeadline() != null) {
			goal.setDeadline(parseGoalDate(dto.getDeadline(), "due date"));
		}
		if (dto.getStartDate() != null) {
			goal.setStartDate(parseGoalDate(dto.getStartDate(), "start date"));
		}

		dto.setCalculationMethod(normalizeCalculationMethod(dto.getCalculationMethod()));
		goalMapper.updateEntity(dto, goal);
		goal.setAssignedEmployeeId(dto.getAssignedEmployeeId());
		if (midYearReview) {
			goal.setEmployeeReviewStatus(GoalReviewStatus.PENDING);
			reopenGoalSheetForObjectiveReview(goalSheet);
		}
		validateActualValueBounds(goal, goal.getActualValue());

		Goal updatedGoal = goalRepository.save(goal);

		log.info("Goal updated successfully. ID: {}", updatedGoal.getId());

		GoalDTO resultDto = goalMapper.toDTO(updatedGoal);
		populateDisplayNames(updatedGoal, resultDto);
		return resultDto;
	}

	@Override
	public GoalDTO saveGoalSheetGoal(Long goalSheetId, GoalDTO dto) {
		GoalSheet goalSheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		boolean midYearReview = isMidYearReview(goalSheet);
		boolean sheetEditable = isDraftOrRevisionRequested(goalSheet) || midYearReview;
		boolean corporateScorecard = "CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode());
		Goal goal = null;
		if (dto.getId() != null) {
			goal = goalRepository.findById(dto.getId())
					.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
			if (!goalSheetId.equals(goal.getGoalSheetId())) {
				throw new IllegalArgumentException("The selected goal does not belong to this goal sheet.");
			}
			if (goal.getEmployeeReviewStatus() == GoalReviewStatus.ACCEPTED && !midYearReview) {
				throw new IllegalStateException("An objective accepted by the employee is locked.");
			}
		}
		boolean returnedObjective = goalSheet.getStatus() == ApplicationStatus.APPROVED
				&& goal != null && goal.getEmployeeReviewStatus() == GoalReviewStatus.REVISION_REQUESTED;
		if (!sheetEditable && !returnedObjective) {
			throw new IllegalStateException(
					"Only draft goal sheets, goal sheets in Mid-Year Review, or objectives returned for revision can be changed.");
		}
		if (goal != null) {
			preserveAssignedAppraiser(goalSheet, goal, dto);
		}
		validateGoalSheetEntry(dto, !corporateScorecard);

		if (dto.getId() == null) {
			goal = new Goal();
			goal.setGoalSheetId(goalSheet.getId());
			goal.setGoalCode(getNextGoalCode());
			goal.setStatus(com.pms.system.enums.KpiStatus.DRAFT);
			goal.setActive(true);
			goal.setVersionNumber(1);
		} else if (returnedObjective || midYearReview) {
			capturePreviousGoalVersion(goal);
		}

		List<String> measures = nonBlankLines(dto.getMeasures());
		List<String> targets = nonBlankLines(dto.getTarget());
		List<BigDecimal> weightages = parseWeightages(dto);
		goal.setGoalTitle(dto.getGoalTitle().trim());
		if (!corporateScorecard) {
			goal.setBscPerspectiveId(dto.getBscPerspectiveId());
			goal.setStartDate(parseGoalDate(dto.getStartDate(), "start date"));
			goal.setDeadline(parseGoalDate(dto.getDeadline(), "due date"));
		}
		goal.setMeasures(String.join("\n", measures));
		goal.setTarget(String.join("\n", targets));
		if (!corporateScorecard) {
			goal.setUnit(dto.getUnit());
			goal.setSubMilestones(dto.getSubMilestones());
			goal.setBaseline(dto.getBaseline());
			goal.setCalculationMethod(normalizeCalculationMethod(dto.getCalculationMethod()));
			goal.setEvidenceSource(dto.getEvidenceSource());
			goal.setBlockers(dto.getBlockers());
			goal.setActualValueMinimum(dto.getActualValueMinimum());
			goal.setActualValueMaximum(dto.getActualValueMaximum());
		}
		goal.setWeightage(weightages.isEmpty() ? null
				: weightages.stream().reduce(BigDecimal.ZERO, BigDecimal::add).doubleValue());
		goal.setWeightageBreakdown(weightages.isEmpty() ? null
				: weightages.stream().map(weightage -> weightage.stripTrailingZeros().toPlainString() + "%")
						.collect(java.util.stream.Collectors.joining("\n")));
		goal.setActualValue(dto.getActualValue());
		validateActualValueBounds(goal, goal.getActualValue());
		goal.setManualScore(dto.getManualScore());
		goal.setRationale(dto.getRationale());
		goal.setRating1Description(dto.getRating1Description());
		goal.setRating2Description(dto.getRating2Description());
		goal.setRating3Description(dto.getRating3Description());
		goal.setRating4Description(dto.getRating4Description());
		goal.setRating5Description(dto.getRating5Description());
		goal.setProgressPercentage(dto.getProgressPercentage() == null ? 0.0 : dto.getProgressPercentage());
		goal.setRemarks(dto.getRemarks());
		goal.setAssignedEmployeeId(dto.getAssignedEmployeeId());
		validateAppraiserAssignment(goalSheet, dto);
		goal.setAssignedEmployeeId(dto.getAssignedEmployeeId());
		if (returnedObjective || midYearReview && dto.getId() != null) {
			goal.setEmployeeReviewStatus(GoalReviewStatus.PENDING);
		} else if (goal.getEmployeeReviewStatus() == null) {
			goal.setEmployeeReviewStatus(GoalReviewStatus.PENDING);
		}

		Goal savedGoal = goalRepository.save(goal);
		if (midYearReview) {
			reopenGoalSheetForObjectiveReview(goalSheet);
		}

		GoalDTO result = goalMapper.toDTO(savedGoal);
		populateWeightageBreakdown(savedGoal, result);
		populateDisplayNames(savedGoal, result);
		return result;
	}

	@Override
	public void deleteGoalSheetGoal(Long goalSheetId, Long goalId) {
		GoalSheet goalSheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		boolean midYearReview = isMidYearReview(goalSheet);
		if (!isDraftOrRevisionRequested(goalSheet) && !midYearReview) {
			throw new IllegalStateException(
					"Goals can only be deleted while the goal sheet is a draft, revision is requested, or the performance cycle is in Mid-Year Review.");
		}
		Goal goal = goalRepository.findById(goalId)
				.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
		if (!goalSheetId.equals(goal.getGoalSheetId())) {
			throw new IllegalArgumentException("The selected goal does not belong to this goal sheet.");
		}
		if (Boolean.FALSE.equals(goal.getActive())) {
			throw new IllegalStateException("This objective has already been deleted.");
		}
		if (goal.getEmployeeReviewStatus() == GoalReviewStatus.ACCEPTED && !midYearReview) {
			throw new IllegalStateException("An objective accepted by the employee is locked.");
		}
		goal.setActive(false);
		goalRepository.save(goal);
		log.info("Goal objective {} soft-deleted from goal sheet {}", goalId, goalSheetId);
	}

	private void capturePreviousGoalVersion(Goal goal) {
		int currentVersion = goal.getVersionNumber() == null ? 1 : goal.getVersionNumber();
		String username = GetCurrentUserUtil.getCurrentUsername();
		StringBuilder snapshot = new StringBuilder()
				.append("Version ").append(currentVersion)
				.append(" | ").append(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE))
				.append(" | revised by ").append(username == null ? "unknown user" : username)
				.append("\nRevision reason: ").append(blank(goal.getEmployeeReviewComments()))
				.append("\nObjective: ").append(blank(goal.getGoalTitle()))
				.append("\nBSC perspective ID: ").append(blank(goal.getBscPerspectiveId()))
				.append("\nStart date: ").append(blank(goal.getStartDate()))
				.append("\nDue date: ").append(blank(goal.getDeadline()))
				.append("\nMeasures: ").append(blank(goal.getMeasures()))
				.append("\nTarget: ").append(blank(goal.getTarget()))
				.append("\nActual-value limits: ").append(blank(goal.getActualValueMinimum()))
				.append(" to ").append(blank(goal.getActualValueMaximum()))
				.append("\nUnit: ").append(blank(goal.getUnit()))
				.append("\nSub-milestones: ").append(blank(goal.getSubMilestones()))
				.append("\nBaseline: ").append(blank(goal.getBaseline()))
				.append("\nCalculation method: ").append(blank(goal.getCalculationMethod()))
				.append("\nEvidence source: ").append(blank(goal.getEvidenceSource()))
				.append("\nBlockers: ").append(blank(goal.getBlockers()))
				.append("\nWeightage: ").append(blank(goal.getWeightage()))
				.append("\nProgress: ").append(blank(goal.getProgressPercentage()))
				.append("\nCompletion evidence: ").append(blank(goal.getCompletionEvidence()))
				.append("\nEmployee comments: ").append(blank(goal.getEmployeeComments()));
		String previousHistory = goal.getRevisionHistory();
		goal.setRevisionHistory(previousHistory == null || previousHistory.isBlank()
				? snapshot.toString()
				: previousHistory + "\n\n" + snapshot);
		goal.setVersionNumber(currentVersion + 1);
	}

	private String blank(Object value) {
		return value == null ? "" : value.toString();
	}

	private String normalizeCalculationMethod(String method) {
		if (method == null || method.isBlank()) {
			return null;
		}
		String normalized = method.trim().toUpperCase(Locale.ROOT);
		if (!java.util.Set.of("MANUAL", "HIGHER_IS_BETTER", "LOWER_IS_BETTER", "THRESHOLD",
				"DEADLINE", "MILESTONE").contains(normalized)) {
			throw new IllegalArgumentException("Select a supported goal calculation method.");
		}
		return normalized;
	}

	private LocalDateTime parseGoalDate(String value, String fieldName) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return LocalDateTime.parse(value, DATE_FORMATTER);
		} catch (java.time.format.DateTimeParseException exception) {
			throw new IllegalArgumentException("Enter a valid goal " + fieldName + ".", exception);
		}
	}

	private void requireActiveBscPerspective(Long bscPerspectiveId) {
		if (bscPerspectiveId == null
				|| bscPerspectiveRepository.findById(bscPerspectiveId)
						.filter(perspective -> Boolean.TRUE.equals(perspective.getActive())).isEmpty()) {
			throw new IllegalArgumentException("Select an active primary BSC perspective for this goal.");
		}
	}

	@Override
	public void acceptGoalObjective(Long goalSheetId, Long goalId) {
		GoalSheet sheet = requireGoalSheetAwaitingEmployeeReview(goalSheetId);
		Goal goal = requireGoalObjective(goalSheetId, goalId);
		if (goal.getEmployeeReviewStatus() == GoalReviewStatus.ACCEPTED) {
			throw new IllegalStateException("This objective has already been accepted.");
		}
		if (goal.getEmployeeReviewStatus() == GoalReviewStatus.REVISION_REQUESTED) {
			throw new IllegalStateException("This objective is awaiting supervisor revision.");
		}
		if (Boolean.FALSE.equals(goal.getActive())) {
			throw new IllegalStateException("An inactive objective cannot be accepted.");
		}
		List<Goal> goals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(goalSheetId);
		List<Goal> activeGoals = GoalSheetWeightageValidator.activeGoals(goals);
		boolean finalObjective = !activeGoals.isEmpty() && activeGoals.stream()
				.filter(item -> !item.getId().equals(goalId))
				.allMatch(item -> item.getEmployeeReviewStatus() == GoalReviewStatus.ACCEPTED);
		if (finalObjective) {
			GoalSheetWeightageValidator.requireOneHundredPercent(activeGoals);
		}
		goal.setEmployeeReviewStatus(GoalReviewStatus.ACCEPTED);
		goal.setEmployeeReviewComments(null);
		goal.setEmployeeReviewedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		goalRepository.save(goal);

		if (!activeGoals.isEmpty() && activeGoals.stream()
				.allMatch(item -> item.getEmployeeReviewStatus() == GoalReviewStatus.ACCEPTED)) {
			sheet.setStatus(ApplicationStatus.ACCEPTED);
			sheet.setApprovedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
			goals.forEach(item -> {
				if (item.getStatus() != com.pms.system.enums.KpiStatus.COMPLETED) {
					item.setStatus(com.pms.system.enums.KpiStatus.IN_PROGRESS);
				}
			});
			goalRepository.saveAll(goals);
		} else {
			sheet.setStatus(ApplicationStatus.APPROVED);
		}
		goalSheetRepository.save(sheet);
		log.info("Employee accepted objective {} on goal sheet {}", goalId, goalSheetId);
	}

	@Override
	public void requestGoalObjectiveRevision(Long goalSheetId, Long goalId, String comments) {
		GoalSheet sheet = requireGoalSheetAwaitingEmployeeReview(goalSheetId);
		if (comments == null || comments.isBlank()) {
			throw new IllegalArgumentException("A revision request must include a justification.");
		}
		Goal goal = requireGoalObjective(goalSheetId, goalId);
		if (goal.getEmployeeReviewStatus() == GoalReviewStatus.ACCEPTED) {
			throw new IllegalStateException("An accepted objective cannot be returned for revision.");
		}
		if (goal.getEmployeeReviewStatus() == GoalReviewStatus.REVISION_REQUESTED) {
			throw new IllegalStateException("This objective is already awaiting supervisor revision.");
		}
		goal.setEmployeeReviewStatus(GoalReviewStatus.REVISION_REQUESTED);
		goal.setEmployeeReviewComments(comments.trim());
		goal.setEmployeeReviewedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		goalRepository.save(goal);
		sheet.setStatus(sheet.isExecutiveSetterManaged()
				? ApplicationStatus.REVISION_REQUESTED : ApplicationStatus.APPROVED);
		goalSheetRepository.save(sheet);
		if (sheet.isExecutiveSetterManaged()) {
			notifyExecutiveGoalSheetSetter(sheet, "Objective returned for revision",
					"The executive returned this objective: " + comments.trim(),
					"/goal-sheets/edit/" + goalSheetId + "?tab=goals");
		} else {
			notifyGoalSupervisor(sheet.getSupervisorId(), goal, sheet.getSheetTitle(),
					"Objective returned for revision", "The employee returned this objective: " + comments.trim(),
					"/goal-sheets/view/" + goalSheetId);
		}
		log.info("Employee returned objective {} on goal sheet {} for revision", goalId, goalSheetId);
	}

	private GoalSheet requireGoalSheetAwaitingEmployeeReview(Long goalSheetId) {
		GoalSheet sheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		if (sheet.getStatus() != ApplicationStatus.DRAFT
				&& sheet.getStatus() != ApplicationStatus.SUBMITTED
				&& sheet.getStatus() != ApplicationStatus.APPROVED) {
			throw new IllegalStateException("This goal sheet is not awaiting employee objective review.");
		}
		return sheet;
	}

	private Goal requireGoalObjective(Long goalSheetId, Long goalId) {
		Goal goal = goalRepository.findById(goalId)
				.orElseThrow(() -> new IllegalArgumentException("Objective not found."));
		if (!goalSheetId.equals(goal.getGoalSheetId())) {
			throw new IllegalArgumentException("The selected objective does not belong to this goal sheet.");
		}
		return goal;
	}

	private void validateAppraiserAssignment(GoalSheet goalSheet, GoalDTO dto) {
		if ("CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode())) {
			Long assignedEmployeeId = dto.getAssignedEmployeeId();
			if (assignedEmployeeId == null) {
				throw new IllegalArgumentException("Select the KPI owner in Assigned To before saving this objective.");
			}
			String appraiserDesignation = employeeRepository.findDesignationNameByEmployeeId(assignedEmployeeId)
					.orElse(null);
			if (!employeeRepository.existsById(assignedEmployeeId)
					|| !GoalAppraiserEligibility.isEligible(appraiserDesignation, null)) {
				throw new IllegalArgumentException("Assign a valid CEO, Chief, Director, or OSM KPI owner.");
			}
			return;
		}
		boolean requiresAssignedAppraiser = goalSheet.getEmployeeId() != null && employeeRepository
						.findDesignationNameByEmployeeId(goalSheet.getEmployeeId())
						.map(GoalAppraiserEligibility::requiresAssignedAppraiser).orElse(false);
		if (!requiresAssignedAppraiser) {
			dto.setAssignedEmployeeId(null);
			return;
		}
		String subjectDesignation = goalSheet.getEmployeeId() == null ? null
				: employeeRepository.findDesignationNameByEmployeeId(goalSheet.getEmployeeId()).orElse(null);
		String appraiserDesignation = dto.getAssignedEmployeeId() == null ? null
				: employeeRepository.findDesignationNameByEmployeeId(dto.getAssignedEmployeeId()).orElse(null);
		if (dto.getAssignedEmployeeId() == null
				|| dto.getAssignedEmployeeId().equals(goalSheet.getEmployeeId())
				|| !employeeRepository.existsById(dto.getAssignedEmployeeId())
				|| !GoalAppraiserEligibility.isEligible(appraiserDesignation, subjectDesignation)) {
			throw new IllegalArgumentException(
					"Assign an appraiser with a CEO, Chief, Director, or OSM designation, excluding the goal sheet owner's role.");
		}
	}

	@Override
	public void updateGoalRating(Long goalSheetId, Long goalId, Long ratingScaleId, String raterUsername) {
		GoalSheet goalSheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		boolean corporateScorecard = "CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode());
		if (!corporateScorecard) {
			requireGoalRatingWindowOpen(goalSheet);
		}
		if (corporateScorecard) {
			if (goalSheet.getCorporateResultsSubmittedAt() != null
					|| goalSheet.getCorporateResultsApprovedAt() != null) {
				throw new IllegalStateException("KPI ratings are locked after Corporate Scorecard results are submitted.");
			}
			if (goalSheet.getStatus() != ApplicationStatus.ACCEPTED
					&& goalSheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
				throw new IllegalStateException("Goals can only be rated after the employee accepts the goal sheet.");
			}
			throw new IllegalStateException("Corporate KPI scores must be entered as manual scores from 1 to 5.");
		} else if (goalSheet.getStatus() != ApplicationStatus.APPROVED
				&& goalSheet.getStatus() != ApplicationStatus.ACCEPTED
				&& goalSheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
			throw new IllegalStateException(
					"The employee must accept the goal sheet before appraisal.");
		}

		Goal goal = goalRepository.findByIdForRatingUpdate(goalId)
				.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
		if (!goalSheetId.equals(goal.getGoalSheetId())) {
			throw new IllegalArgumentException("The selected goal does not belong to this goal sheet.");
		}
		if (!corporateScorecard && (goal.getEmployeeReviewStatus() != GoalReviewStatus.ACCEPTED
				|| goal.getEmployeeCompletionSavedAt() == null
						&& goal.getStatus() != com.pms.system.enums.KpiStatus.COMPLETED)) {
			throw new IllegalStateException(
					"The employee must accept the objective and save its completion before the appraiser rates it.");
		}
		if (!corporateScorecard && goal.getSelfRatingScaleId() == null) {
			throw new IllegalStateException(
					"The employee must save a self-assessment before the appraiser can rate this objective.");
		}

		String normalizedRaterUsername = normalizeRaterUsername(raterUsername);
		if (goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(goalId, normalizedRaterUsername)) {
			throw new IllegalStateException("You have already submitted an appraisal rating for this goal.");
		}

		RatingScale ratingScale = getLikertRatingScale(ratingScaleId);
		goal.setRatingScaleId(ratingScale.getId());
		goal.setRatingGuideline(formatRatingGuideline(ratingScale));
		goalRepository.save(goal);

		GoalRatingSubmission submission = new GoalRatingSubmission();
		submission.setGoalId(goalId);
		submission.setRaterUsername(normalizedRaterUsername);
		submission.setRatingScaleId(ratingScale.getId());
		goalRatingSubmissionRepository.save(submission);
		recordAppraisalRating(goalSheet, goal, ratingScale, normalizedRaterUsername);
	}

	@Override
	@Transactional(readOnly = true)
	public boolean hasSubmittedAppraiserRating(Long goalId, String raterUsername) {
		if (goalId == null || raterUsername == null || raterUsername.isBlank()) {
			return false;
		}
		return goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(
				goalId, normalizeRaterUsername(raterUsername));
	}

	private String normalizeRaterUsername(String raterUsername) {
		if (raterUsername == null || raterUsername.isBlank()) {
			throw new IllegalArgumentException("An authenticated user is required to submit an appraisal rating.");
		}
		return raterUsername.trim().toUpperCase(Locale.ROOT);
	}

	private void recordAppraisalRating(GoalSheet goalSheet, Goal goal, RatingScale ratingScale,
			String raterUsername) {
		User rater = userRepository.findByUsername(raterUsername).orElse(null);
		String raterName = rater == null ? raterUsername : Stream.of(
				rater.getFirstname(), rater.getMiddlename(), rater.getLastname())
				.filter(name -> name != null && !name.isBlank())
				.map(String::trim)
				.collect(Collectors.joining(" "));
		if (raterName.isBlank()) {
			raterName = raterUsername;
		}

		String ratingValue = BigDecimal.valueOf(ratingScale.getRatingValue()).stripTrailingZeros().toPlainString()
				+ " - " + ratingScale.getRatingName();
		AuditLogDTO audit = new AuditLogDTO();
		audit.setLogCode("AUD" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		audit.setUserId(rater == null ? null : rater.getId());
		audit.setUsername(raterUsername);
		audit.setActionType(AuditActionType.SUBMITTED);
		audit.setEntityType(AuditEntityType.GOAL_SHEET);
		audit.setEntityId(goalSheet.getId());
		audit.setNewValue("Goal " + goal.getId() + " \"" + goal.getGoalTitle() + "\": " + ratingValue);
		audit.setDetails("Appraisal rating submitted by " + raterName + " (" + raterUsername
				+ ") for goal " + goal.getId() + " \"" + goal.getGoalTitle() + "\": " + ratingValue + ".");
		auditLogService.createAuditLog(audit);
	}

	@Override
	public void updateCorporateGoalResult(Long goalSheetId, Long goalId, String actualValue, String evidence,
			BigDecimal manualScore) {
		GoalSheet goalSheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		if (!"CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode())) {
			throw new IllegalArgumentException("KPI results can only be updated on a Corporate Scorecard.");
		}
		if (manualScore != null) {
			requireGoalRatingWindowOpen(goalSheet);
		}
		if (goalSheet.getStatus() != ApplicationStatus.ACCEPTED
				&& goalSheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
			throw new IllegalStateException("Corporate KPI results can only be updated after the scorecard is accepted.");
		}
		if (goalSheet.getCorporateResultsSubmittedAt() != null
				|| goalSheet.getCorporateResultsApprovedAt() != null) {
			throw new IllegalStateException("Corporate KPI results are locked after submission for Board review.");
		}
		if (actualValue != null && actualValue.length() > 1000
				|| evidence != null && evidence.length() > 1000) {
			throw new IllegalArgumentException("Actual results and supporting evidence must be 1,000 characters or fewer.");
		}
		if (manualScore != null && (manualScore.compareTo(BigDecimal.ONE) < 0
				|| manualScore.compareTo(BigDecimal.valueOf(5)) > 0
				|| manualScore.scale() > 2)) {
			throw new IllegalArgumentException("Corporate KPI scores must be between 1 and 5 with at most two decimal places.");
		}
		Goal goal = goalRepository.findById(goalId)
				.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
		if (!goalSheetId.equals(goal.getGoalSheetId()) || Boolean.FALSE.equals(goal.getActive())) {
			throw new IllegalArgumentException("Select an active KPI from this Corporate Scorecard.");
		}
		if (actualValue != null) {
			validateActualValueBounds(goal, actualValue);
		}
		if (actualValue == null && evidence == null && manualScore == null) {
			throw new IllegalArgumentException("Provide an actual result, supporting evidence, or manual KPI score.");
		}
		String previousValue = "actual=" + goal.getActualValue() + "; evidence=" + goal.getCompletionEvidence()
				+ "; score=" + goal.getManualScore();
		if (actualValue != null) {
			goal.setActualValue(normalizeCorporateResult(actualValue));
		}
		if (evidence != null) {
			goal.setCompletionEvidence(normalizeCorporateResult(evidence));
		}
		if (manualScore != null) {
			goal.setManualScore(manualScore);
		}
		goalRepository.save(goal);
		recordCorporateResultChange(goal, previousValue,
				"actual=" + goal.getActualValue() + "; evidence=" + goal.getCompletionEvidence()
						+ "; score=" + goal.getManualScore());
	}

	@Override
	public void submitGoalSheetForAppraisal(Long goalSheetId) {
		GoalSheet goalSheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		if ("CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode())) {
			throw new IllegalStateException("Corporate scorecards do not use employee completion submission.");
		}
		if (goalSheet.getStatus() != ApplicationStatus.ACCEPTED) {
			throw new IllegalStateException("Only an accepted goal sheet can be submitted for appraisal.");
		}

		List<Goal> goals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(goalSheetId);
		if (goals.isEmpty()) {
			throw new IllegalStateException("Add at least one objective before submitting the goal sheet.");
		}
		if (goals.stream().anyMatch(goal -> goal.getEmployeeReviewStatus() != GoalReviewStatus.ACCEPTED
				|| (goal.getEmployeeCompletionSavedAt() == null && goal.getStatus() != KpiStatus.COMPLETED)
				|| goal.getSelfRatingScaleId() == null)) {
			throw new IllegalStateException(
					"Save completion and self-rating for every accepted objective before submitting this goal sheet.");
		}
		if (goals.stream().anyMatch(goal -> goal.getStatus() != KpiStatus.COMPLETED
				&& goal.getProgressPercentage() != null
				&& goal.getProgressPercentage() >= 100
				&& (goal.getEmployeeComments() == null || goal.getEmployeeComments().isBlank())
				&& (goal.getCompletionEvidence() == null || goal.getCompletionEvidence().isBlank()))) {
			throw new IllegalStateException(
					"Provide evidence or an employee comment for every completed goal before appraisal submission.");
		}
		if (requiresAssignedAppraiser(goalSheet)
				&& goals.stream().anyMatch(goal -> goal.getAssignedEmployeeId() == null
						|| !employeeRepository.existsById(goal.getAssignedEmployeeId()))) {
			throw new IllegalStateException("Assign an appraiser to every objective before submitting this goal sheet.");
		}

		Employee subject = employeeRepository.findById(goalSheet.getEmployeeId())
				.orElseThrow(() -> new IllegalStateException("The assigned employee could not be found."));
		boolean reportingHierarchyWorkflow = goalSheet.isExecutiveSetterManaged();
		Employee initialAuthority = reportingHierarchyWorkflow
				? approvalRoutingService.getInitialAuthority(subject, true)
				: approvalRoutingService.getInitialAuthority(subject);
		goalSheet.setSupervisorId(initialAuthority == null ? null : initialAuthority.getId());
		if ((!GoalSheetApprovalPolicy.isChiefExecutive(subject) || reportingHierarchyWorkflow)
				&& initialAuthority == null) {
			throw new IllegalStateException(
					"No reporting authority is assigned to this appraisal step.");
		}

		List<Long> appraiserIds = getGoalSheetAppraiserIds(goalSheet, goals, subject, initialAuthority);
		if (appraiserIds.isEmpty() || appraiserIds.stream().anyMatch(appraiserId ->
				!employeeRepository.existsById(appraiserId))) {
			throw new IllegalStateException("No reporting authority is assigned to this appraisal step.");
		}

		goalSheet.setStatus(ApplicationStatus.IN_PROGRESS);
		goalSheetRepository.save(goalSheet);
		appraiserIds.forEach(appraiserId -> notifyGoalSheetAppraiser(appraiserId, goalSheet));
	}

	@Override
	public void updateGoalSelfAssessment(Long goalSheetId, Long goalId, Long ratingScaleId, String feedback) {
		GoalSheet goalSheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		requireGoalRatingWindowOpen(goalSheet);
		Goal goal = goalRepository.findById(goalId)
				.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
		if (!goalSheetId.equals(goal.getGoalSheetId())) {
			throw new IllegalArgumentException("The selected goal does not belong to this goal sheet.");
		}
		if (!isGoalOpenForTracking(goalSheet.getStatus())
				|| goal.getEmployeeReviewStatus() != GoalReviewStatus.ACCEPTED) {
			throw new IllegalStateException("Self-assessment is available after the employee accepts this objective.");
		}
		if (goal.getRatingScaleId() != null) {
			throw new IllegalStateException(
					"Self-assessment must be saved before an appraiser submits a rating for this objective.");
		}
		if (feedback != null && feedback.length() > 1000) {
			throw new IllegalArgumentException("Self-feedback must be 1,000 characters or fewer.");
		}
		if (goal.getSelfRatingScaleId() != null) {
			throw new IllegalStateException("Self-assessment has already been saved and is locked.");
		}
		RatingScale ratingScale = getLikertRatingScale(ratingScaleId);
		goal.setSelfRatingScaleId(ratingScale.getId());
		goal.setSelfFeedback(feedback == null ? null : feedback.trim());
		goalRepository.save(goal);
	}

	private RatingScale getLikertRatingScale(Long ratingScaleId) {
		RatingScale ratingScale = ratingScaleRepository.findById(ratingScaleId)
				.filter(scale -> Boolean.TRUE.equals(scale.getActive()))
				.orElseThrow(() -> new IllegalArgumentException("Select an active rating."));
		if (ratingScale.getRatingValue() == null || ratingScale.getRatingValue() < 1
				|| ratingScale.getRatingValue() > 5
				|| ratingScale.getRatingValue() != Math.rint(ratingScale.getRatingValue())) {
			throw new IllegalArgumentException("Ratings must use a whole-number Likert value from 1 to 5.");
		}
		return ratingScale;
	}

	@Override
	public void updateGoalCompletion(Long goalSheetId, Long goalId, Double completionPercentage) {
		updateGoalCompletion(goalSheetId, goalId, completionPercentage, null, null);
	}

	@Override
	public void updateGoalCompletion(Long goalSheetId, Long goalId, Double completionPercentage,
			String completionComment, String completionEvidence) {
		if (completionPercentage == null || completionPercentage < 0 || completionPercentage > 100) {
			throw new IllegalArgumentException("Completion must be between 0 and 100.");
		}
		if (completionPercentage == 100
				&& (completionComment == null || completionComment.isBlank())
				&& (completionEvidence == null || completionEvidence.isBlank())) {
			throw new IllegalArgumentException("Provide completion evidence or a comment when marking a goal complete.");
		}
		if (completionComment != null && completionComment.length() > 500
				|| completionEvidence != null && completionEvidence.length() > 1000) {
			throw new IllegalArgumentException("Completion comments must be 500 characters and evidence 1,000 characters or fewer.");
		}

		GoalSheet goalSheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));

		Goal goal = goalRepository.findById(goalId)
				.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
		if (!goalSheetId.equals(goal.getGoalSheetId())) {
			throw new IllegalArgumentException("The selected goal does not belong to this goal sheet.");
		}
		if (!isGoalOpenForTracking(goalSheet.getStatus())
				|| goal.getEmployeeReviewStatus() != GoalReviewStatus.ACCEPTED) {
			throw new IllegalStateException("Completion can be updated after the employee accepts this objective.");
		}
		if (goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED
				|| goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETED) {
			throw new IllegalStateException("This goal is locked while completion is under review or approved.");
		}
		if (goal.getEmployeeCompletionSavedAt() != null) {
			throw new IllegalStateException("Completion has already been saved and is locked.");
		}

		goal.setProgressPercentage(completionPercentage);
		if (completionComment != null) {
			goal.setEmployeeComments(completionComment.trim());
		}
		if (completionEvidence != null) {
			goal.setCompletionEvidence(completionEvidence.trim());
		}
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		goalRepository.save(goal);
	}

	private boolean isGoalOpenForTracking(ApplicationStatus status) {
		return status == ApplicationStatus.DRAFT
				|| status == ApplicationStatus.SUBMITTED
				|| status == ApplicationStatus.APPROVED
				|| status == ApplicationStatus.ACCEPTED
				|| status == ApplicationStatus.IN_PROGRESS;
	}

	private void requireGoalRatingWindowOpen(GoalSheet goalSheet) {
		boolean ratingWindowOpen = goalSheet.getPerformanceCycleId() != null
				&& performanceCycleRepository.findById(goalSheet.getPerformanceCycleId())
						.filter(GoalRatingWindowPolicy::isOpen)
						.isPresent();
		if (!ratingWindowOpen) {
			throw new IllegalStateException(
					"Goal self-assessment and appraisal ratings are only available during the rating stage for the selected cycle type.");
		}
	}

	private void validateGoalSheetEntry(GoalDTO dto) {
		validateGoalSheetEntry(dto, true);
	}

	private void validateGoalSheetEntry(GoalDTO dto, boolean requireScheduleAndPerspective) {
		if (dto.getGoalTitle() == null || dto.getGoalTitle().isBlank()) {
			throw new IllegalArgumentException("Enter an objective.");
		}
		if (requireScheduleAndPerspective && (dto.getDeadline() == null || dto.getDeadline().isBlank())) {
			throw new IllegalArgumentException("Enter a due date for this goal.");
		}
		LocalDateTime startDate = parseGoalDate(dto.getStartDate(), "start date");
		LocalDateTime deadline = parseGoalDate(dto.getDeadline(), "due date");
		if (startDate != null && deadline != null && deadline.isBefore(startDate)) {
			throw new IllegalArgumentException("The due date cannot be before the start date.");
		}
		List<String> measures = nonBlankLines(dto.getMeasures());
		List<String> targets = nonBlankLines(dto.getTarget());
		if (requireScheduleAndPerspective) {
			requireActiveBscPerspective(dto.getBscPerspectiveId());
		}
		if (measures.isEmpty()) {
			throw new IllegalArgumentException("Enter the measures for this objective.");
		}
		if (targets.isEmpty()) {
			throw new IllegalArgumentException("Enter a target for this objective.");
		}
		if (measures.size() != targets.size()) {
			throw new IllegalArgumentException("Enter the same number of measure and target lines, in matching order.");
		}
		List<BigDecimal> weightages = parseWeightages(dto);
		if (!weightages.isEmpty() && weightages.size() != measures.size()) {
			throw new IllegalArgumentException("Enter one weightage line for each measure and target line.");
		}
		if (dto.getGoalTitle().length() > 200 || dto.getMeasures().length() > 500
				|| dto.getTarget().length() > 500
				|| (dto.getUnit() != null && dto.getUnit().length() > 100)
				|| (dto.getSubMilestones() != null && dto.getSubMilestones().length() > 2000)
				|| (dto.getBaseline() != null && dto.getBaseline().length() > 500)
				|| (dto.getEvidenceSource() != null && dto.getEvidenceSource().length() > 500)
				|| (dto.getBlockers() != null && dto.getBlockers().length() > 1000)
				|| (dto.getWeightageBreakdown() != null && dto.getWeightageBreakdown().length() > 500)
				|| (dto.getRemarks() != null && dto.getRemarks().length() > 1000)) {
			throw new IllegalArgumentException("One or more goal fields exceed the allowed length.");
		}
		validateActualValueBounds(dto.getActualValueMinimum(), dto.getActualValueMaximum());
		BigDecimal totalWeightage = BigDecimal.ZERO;
		for (BigDecimal weightage : weightages) {
			if (weightage.signum() < 0 || weightage.compareTo(BigDecimal.valueOf(100)) > 0) {
				throw new IllegalArgumentException("Each weightage must be between 0 and 100.");
			}
			totalWeightage = totalWeightage.add(weightage);
		}
		if (totalWeightage.compareTo(BigDecimal.valueOf(100)) > 0) {
			throw new IllegalArgumentException("Weightages for one objective cannot total more than 100%.");
		}
		if (dto.getActualValue() != null && dto.getActualValue().length() > 1000
				|| dto.getRationale() != null && dto.getRationale().length() > 1000) {
			throw new IllegalArgumentException("Actual and rationale fields must be 1000 characters or fewer.");
		}
		if (dto.getManualScore() != null && dto.getManualScore().signum() < 0) {
			throw new IllegalArgumentException("Score cannot be negative.");
		}
		if (dto.getProgressPercentage() != null
				&& (dto.getProgressPercentage() < 0 || dto.getProgressPercentage() > 100)) {
			throw new IllegalArgumentException("Completion must be between 0 and 100.");
		}
		if (dto.getAssignedEmployeeId() != null && !employeeRepository.existsById(dto.getAssignedEmployeeId())) {
			throw new IllegalArgumentException("Select a valid employee for this objective.");
		}
	}

	private void validateActualValueBounds(BigDecimal minimum, BigDecimal maximum) {
		validateActualValueBound(minimum);
		validateActualValueBound(maximum);
		if (minimum != null && maximum != null && minimum.compareTo(maximum) > 0) {
			throw new IllegalArgumentException("The minimum actual-value limit cannot exceed the maximum.");
		}
	}

	private void validateActualValueBound(BigDecimal bound) {
		if (bound != null) {
			BigDecimal normalized = bound.stripTrailingZeros();
			int integerDigits = Math.max(normalized.precision() - normalized.scale(), 0);
			if (normalized.scale() <= 4 && integerDigits <= 14) {
				return;
			}
			throw new IllegalArgumentException("Actual-value limits must fit within 18 digits and 4 decimal places.");
		}
	}

	private void validateActualValueBounds(Goal goal, String actualValue) {
		if (goal.getActualValueMinimum() == null && goal.getActualValueMaximum() == null) {
			return;
		}
		BigDecimal actual = parseNumericResult(actualValue);
		if (actual == null) {
			throw new IllegalArgumentException(
					"Enter a numeric actual result when minimum or maximum data-entry limits are configured.");
		}
		if (goal.getActualValueMinimum() != null && actual.compareTo(goal.getActualValueMinimum()) < 0
				|| goal.getActualValueMaximum() != null && actual.compareTo(goal.getActualValueMaximum()) > 0) {
			throw new IllegalArgumentException("The actual result is outside the configured KPI data-entry limits.");
		}
	}

	private void populateWeightageBreakdown(Goal goal, GoalDTO dto) {
		if (goal.getWeightageBreakdown() != null && !goal.getWeightageBreakdown().isBlank()) {
			dto.setWeightageBreakdown(goal.getWeightageBreakdown());
		} else if (goal.getWeightage() != null) {
			dto.setWeightageBreakdown(
					BigDecimal.valueOf(goal.getWeightage()).stripTrailingZeros().toPlainString() + "%");
		} else {
			dto.setWeightageBreakdown("");
		}
	}

	private List<String> nonBlankLines(String value) {
		if (value == null || value.isBlank()) {
			return List.of();
		}
		return value.lines().map(String::trim).filter(line -> !line.isEmpty()).toList();
	}

	private List<BigDecimal> parseWeightages(GoalDTO dto) {
		List<String> weightageLines = nonBlankLines(dto.getWeightageBreakdown());
		if (weightageLines.isEmpty()) {
			if (dto.getWeightage() == null) {
				return List.of();
			}
			if (!Double.isFinite(dto.getWeightage())) {
				throw new IllegalArgumentException("Weightage must be a valid number.");
			}
			return List.of(BigDecimal.valueOf(dto.getWeightage()));
		}
		try {
			return weightageLines.stream()
					.map(line -> line.endsWith("%") ? line.substring(0, line.length() - 1).trim() : line)
					.map(BigDecimal::new).toList();
		} catch (NumberFormatException exception) {
			throw new IllegalArgumentException("Enter a valid number on each weightage line.", exception);
		}
	}

	private String formatRatingGuideline(RatingScale scale) {
		String rating = scale.getRatingValue() == null ? scale.getRatingName()
				: BigDecimal.valueOf(scale.getRatingValue()).stripTrailingZeros().toPlainString();
		String description = scale.getDescription() == null || scale.getDescription().isBlank()
				? scale.getRatingName() : scale.getDescription().trim();
		return rating + " - " + description;
	}

	@Override
	public void updateProgress(Long id, Double progressPercentage, String progressComment) {
		log.info("Updating goal progress ID: {} to {}%", id, progressPercentage);
		if (progressComment == null || progressComment.isBlank()) {
			throw new IllegalArgumentException("A comment is required when updating goal progress.");
		}

		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));

		if (progressPercentage < 0 || progressPercentage > 100) {
			throw new RuntimeException("Progress percentage must be between 0 and 100");
		}
		if (goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED
				|| goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETED) {
			throw new IllegalStateException("This goal is locked while completion is under review or approved.");
		}
		if (goal.getEmployeeCompletionSavedAt() != null) {
			throw new IllegalStateException("Completion has already been saved and is locked.");
		}
		GoalSheet goalSheet = goalSheetRepository.findById(goal.getGoalSheetId())
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		if (goalSheet.getStatus() != ApplicationStatus.ACCEPTED
				&& goalSheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
			throw new IllegalStateException("Goal completion can only be updated while tracking is open.");
		}

		Double previousProgress = goal.getProgressPercentage();
		String previousComment = goal.getEmployeeComments();
		goal.setProgressPercentage(progressPercentage);
		goal.setEmployeeComments(progressComment);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		goalRepository.save(goal);
		recordProgressChange(goal, previousProgress, previousComment, progressPercentage, progressComment);

		log.info("Goal progress updated successfully. ID: {}", id);
	}

	@Override
	public void submitGoalCompletion(Long goalId) {
		Goal goal = goalRepository.findById(goalId)
				.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
		GoalSheet sheet = goalSheetRepository.findById(goal.getGoalSheetId())
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		if (sheet.getStatus() != ApplicationStatus.ACCEPTED
				&& sheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
			throw new IllegalStateException("This goal sheet is not open for completion submission.");
		}
		if (goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED
				|| goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETED) {
			throw new IllegalStateException("This goal has already been submitted or approved.");
		}

		List<Task> tasks = taskRepository.findByGoalIdOrderByTaskTitleAsc(goalId);
		if (tasks.isEmpty()) {
			throw new IllegalStateException("Add at least one task before submitting this goal for approval.");
		}
		if (tasks.stream().anyMatch(task -> task.getCompletionPercentage() == null)) {
			throw new IllegalStateException("Save a completion percentage for every task before submitting this goal.");
		}

		goal.setStatus(com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED);
		goalRepository.save(goal);
		notifyGoalSupervisor(sheet.getSupervisorId(), goal, sheet.getSheetTitle(),
				"Goal achievement submitted for approval", "The employee submitted task completion updates for "
						+ goal.getGoalTitle() + ".", "/goals/edit/" + goalId + "?tab=tasks");
	}

	@Override
	public void approveGoalCompletion(Long goalId, String comments) {
		Goal goal = requireSubmittedGoalCompletion(goalId);
		goal.setSupervisorComments(comments);
		goal.setProgressPercentage(calculateGoalTaskCompletion(goalId));
		goal.setStatus(com.pms.system.enums.KpiStatus.COMPLETED);
		goalRepository.save(goal);
		GoalSheet sheet = goalSheetRepository.findById(goal.getGoalSheetId())
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		notifyGoalSupervisor(sheet.getEmployeeId(), goal, sheet.getSheetTitle(),
				"Goal achievement approved", "Your achievement for " + goal.getGoalTitle() + " was approved.",
				"/goals/edit/" + goalId);
	}

	private Double calculateGoalTaskCompletion(Long goalId) {
		List<Task> tasks = taskRepository.findByGoalIdOrderByTaskTitleAsc(goalId);
		if (tasks.isEmpty()) {
			return 0.0;
		}
		return tasks.stream()
				.map(Task::getCompletionPercentage)
				.filter(java.util.Objects::nonNull)
				.mapToDouble(Double::doubleValue)
				.average()
				.orElse(0.0);
	}

	@Override
	public void returnGoalCompletion(Long goalId, String comments) {
		if (comments == null || comments.isBlank()) {
			throw new IllegalArgumentException("Provide a reason when returning this goal for revision.");
		}
		if (comments.length() > 500) {
			throw new IllegalArgumentException("Return reason must be 500 characters or fewer.");
		}
		Goal goal = requireSubmittedGoalCompletion(goalId);
		goal.setSupervisorComments(comments.trim());
		goal.setStatus(com.pms.system.enums.KpiStatus.IN_PROGRESS);
		goal.setEmployeeCompletionSavedAt(null);
		goalRepository.save(goal);
		GoalSheet sheet = goalSheetRepository.findById(goal.getGoalSheetId())
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		notifyGoalSupervisor(sheet.getEmployeeId(), goal, sheet.getSheetTitle(),
				"Goal achievement returned for revision",
				"Your achievement for " + goal.getGoalTitle() + " was returned: " + comments.trim(),
				"/goals/edit/" + goalId);
	}

	private Goal requireSubmittedGoalCompletion(Long goalId) {
		Goal goal = goalRepository.findById(goalId)
				.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
		if (goal.getStatus() != com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED) {
			throw new IllegalStateException("Only a submitted goal achievement can be reviewed.");
		}
		return goal;
	}

	private void notifyGoalSupervisor(Long employeeId, Goal goal, String sheetTitle,
			String subject, String message, String link) {
		notifyEmployee(employeeId, subject, message + " Goal sheet: " + sheetTitle, link);
	}

	private void notifyExecutiveGoalSheetSetter(GoalSheet sheet, String subject, String message, String link) {
		String creatorLogin = sheet.getCreatedBy();
		if (creatorLogin == null || creatorLogin.isBlank()) {
			log.warn("Cannot notify setter for goal sheet {} because the creator is not recorded.", sheet.getId());
			return;
		}
		Employee creator = userRepository.findByUsername(creatorLogin)
				.flatMap(user -> EmployeeIdentityResolver.resolve(employeeRepository, creatorLogin,
						user.getEmailAddress()))
				.orElse(null);
		if (creator == null) {
			log.warn("Cannot notify setter {} for goal sheet {} because no employee profile is linked.",
					creatorLogin, sheet.getId());
			return;
		}
		notifyEmployee(creator.getId(), subject, message + " Goal sheet: " + sheet.getSheetTitle(), link);
	}

	private void notifyGoalSheetAppraiser(Long employeeId, GoalSheet goalSheet) {
		notifyEmployee(employeeId, "Goal sheet appraisal action required",
				"The goal sheet " + goalSheet.getSheetTitle()
						+ " is ready for your appraisal rating and approval.",
				"/goal-sheets/view/" + goalSheet.getId());
	}

	private void notifyEmployee(Long employeeId, String subject, String message, String link) {
		if (employeeId == null || employeeRepository.findById(employeeId).isEmpty()) {
			log.warn("Skipping goal notification because employee {} does not exist", employeeId);
			return;
		}
		NotificationDTO notification = new NotificationDTO();
		notification.setNotificationCode("NTF" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		notification.setEmployeeId(employeeId);
		notification.setNotificationType("GOAL_APPROVAL");
		notification.setSubject(subject);
		notification.setMessage(message);
		notification.setLink(link);
		notification.setPriority("HIGH");
		notificationService.createNotification(notification);
	}

	private List<Long> getGoalSheetAppraiserIds(GoalSheet goalSheet, List<Goal> goals,
			Employee subject, Employee initialAuthority) {
		if (GoalSheetApprovalPolicy.isChiefExecutive(subject) && !goalSheet.isExecutiveSetterManaged()) {
			return goals.stream()
					.map(Goal::getAssignedEmployeeId)
					.filter(java.util.Objects::nonNull)
					.distinct()
					.toList();
		}
		java.util.stream.Stream<Long> initialAuthorityId = initialAuthority == null
				? java.util.stream.Stream.empty()
				: java.util.stream.Stream.of(initialAuthority.getId());
		java.util.stream.Stream<Long> assignedAppraiserIds = requiresAssignedAppraiser(goalSheet)
				? goals.stream().map(Goal::getAssignedEmployeeId).filter(java.util.Objects::nonNull)
				: java.util.stream.Stream.empty();
		return java.util.stream.Stream.concat(initialAuthorityId, assignedAppraiserIds)
				.distinct()
				.toList();
	}

	private boolean requiresAssignedAppraiser(GoalSheet goalSheet) {
		if ("CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode())) {
			return true;
		}
		if (goalSheet.getEmployeeId() == null) {
			return false;
		}
		return employeeRepository.findById(goalSheet.getEmployeeId())
				.map(GoalSheetApprovalPolicy::isChiefExecutive)
				.orElse(false)
				|| employeeRepository.findDesignationNameByEmployeeId(goalSheet.getEmployeeId())
						.map(GoalAppraiserEligibility::requiresAssignedAppraiser)
						.orElse(false);
	}

	private void preserveAssignedAppraiser(GoalSheet goalSheet, Goal goal, GoalDTO dto) {
		if (dto.getAssignedEmployeeId() == null
				&& ("CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode())
						|| requiresAssignedAppraiser(goalSheet))) {
			dto.setAssignedEmployeeId(goal.getAssignedEmployeeId());
		}
	}

	@Override
	public void deactivateGoal(Long id) {
		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));
		deleteGoalSheetGoal(goal.getGoalSheetId(), id);
	}

	@Override
	public void activateGoal(Long id) {
		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));
		goal.setActive(true);
		goalRepository.save(goal);
		log.info("Goal activated successfully. ID: {}", id);
	}

	private GoalSheet requireEditableGoalSheet(Long goalSheetId) {
		GoalSheet goalSheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + goalSheetId));
		if (!isDraftOrRevisionRequested(goalSheet) && !isMidYearReview(goalSheet)) {
			throw new IllegalStateException(
					"Goals can only be changed while the goal sheet is a draft, revision is requested, or the performance cycle is in Mid-Year Review.");
		}
		return goalSheet;
	}

	private boolean isDraftOrRevisionRequested(GoalSheet goalSheet) {
		return goalSheet.getStatus() == ApplicationStatus.DRAFT
				|| goalSheet.getStatus() == ApplicationStatus.REVISION_REQUESTED;
	}

	private boolean isMidYearReview(GoalSheet goalSheet) {
		return goalSheet.getPerformanceCycleId() != null
				&& performanceCycleRepository.findById(goalSheet.getPerformanceCycleId())
						.filter(MidYearReviewWindowPolicy::isOpen)
						.isPresent();
	}

	private void reopenGoalSheetForObjectiveReview(GoalSheet goalSheet) {
		if (goalSheet.getStatus() == ApplicationStatus.ACCEPTED
				|| goalSheet.getStatus() == ApplicationStatus.IN_PROGRESS) {
			goalSheet.setStatus(ApplicationStatus.APPROVED);
			goalSheetRepository.save(goalSheet);
		}
	}

	private void recordProgressChange(Goal goal, Double previousProgress, String previousComment,
			Double progressPercentage, String progressComment) {
		String username = GetCurrentUserUtil.getCurrentUsername();
		AuditLogDTO audit = new AuditLogDTO();
		audit.setLogCode("AUD" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		audit.setUserId(userRepository.findByUsername(username).map(user -> user.getId()).orElse(null));
		audit.setUsername(username);
		audit.setActionType(AuditActionType.UPDATED);
		audit.setEntityType(AuditEntityType.KPI_PROGRESS);
		audit.setEntityId(goal.getId());
		audit.setOldValue("progress=" + previousProgress + "; comment=" + previousComment);
		audit.setNewValue("progress=" + progressPercentage + "; comment=" + progressComment);
		audit.setDetails("Goal progress update with employee justification.");
		auditLogService.createAuditLog(audit);
	}

	private void recordCorporateResultChange(Goal goal, String oldValue, String newValue) {
		String username = GetCurrentUserUtil.getCurrentUsername();
		AuditLogDTO audit = new AuditLogDTO();
		audit.setLogCode("AUD" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		audit.setUserId(userRepository.findByUsername(username).map(user -> user.getId()).orElse(null));
		audit.setUsername(username);
		audit.setActionType(AuditActionType.UPDATED);
		audit.setEntityType(AuditEntityType.GOAL);
		audit.setEntityId(goal.getId());
		audit.setOldValue(oldValue);
		audit.setNewValue(newValue);
		audit.setDetails("Corporate Scorecard KPI actual result and supporting evidence updated.");
		auditLogService.createAuditLog(audit);
	}

	private String normalizeCorporateResult(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
