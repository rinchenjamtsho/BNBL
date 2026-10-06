package com.pms.system.goal.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.goal.service.GoalService;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.Task;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.entity.StrategicObjective;
import com.pms.system.pms.entity.Okr;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.mapper.GoalMapper;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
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

	private final GoalSheetRepository goalSheetRepository;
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
		int year = LocalDate.now().getYear();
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
		if (dto.getBscPerspectiveId() == null) {
			throw new IllegalArgumentException("Every goal must be linked to a BSC perspective.");
		}
		if (dto.getStrategicObjectiveId() == null && dto.getOkrId() == null) {
			throw new IllegalArgumentException("Link the goal to a strategic objective or an OKR.");
		}
		if (dto.getStrategicObjectiveId() != null && dto.getOkrId() != null) {
			throw new IllegalArgumentException("Link the goal to either a strategic objective or an OKR, not both.");
		}

		Goal goal = goalMapper.toEntity(dto);

		GoalSheet goalSheet = requireEditableGoalSheet(dto.getGoalSheetId());
		goal.setGoalSheetId(goalSheet.getId());

		if (dto.getStrategicObjectiveId() != null) {
			StrategicObjective objective = strategicObjectiveRepository.findById(dto.getStrategicObjectiveId())
					.orElseThrow(() -> new RuntimeException("Strategic objective not found with ID: " + dto.getStrategicObjectiveId()));
			goal.setStrategicObjectiveId(objective.getId());
		}

		if (dto.getOkrId() != null) {
			Okr okr = okrRepository.findById(dto.getOkrId())
					.orElseThrow(() -> new RuntimeException("OKR not found with ID: " + dto.getOkrId()));
			goal.setOkrId(okr.getId());
		}

		if (dto.getBscPerspectiveId() != null) {
			BscPerspective perspective = bscPerspectiveRepository.findById(dto.getBscPerspectiveId())
					.orElseThrow(() -> new RuntimeException("BSC perspective not found with ID: " + dto.getBscPerspectiveId()));
			goal.setBscPerspectiveId(perspective.getId());
		}

		if (goal.getProgressPercentage() == null) {
			goal.setProgressPercentage(0.0);
		}

		Goal savedGoal = goalRepository.save(goal);

		log.info("Goal created successfully. ID: {}", savedGoal.getId());

		GoalDTO resultDto = goalMapper.toDTO(savedGoal);
		if (savedGoal.getGoalSheetId() != null) {
			goalSheetRepository.findById(savedGoal.getGoalSheetId()).ifPresent(sheet -> {
				resultDto.setGoalSheetTitle(sheet.getSheetTitle());
			});
		}
		if (savedGoal.getStrategicObjectiveId() != null) {
			strategicObjectiveRepository.findById(savedGoal.getStrategicObjectiveId()).ifPresent(objective -> {
				resultDto.setStrategicObjectiveName(objective.getObjectiveName());
			});
		}
		if (savedGoal.getOkrId() != null) {
			okrRepository.findById(savedGoal.getOkrId()).ifPresent(okr -> {
				resultDto.setOkrName(okr.getObjective());
			});
		}
		if (savedGoal.getBscPerspectiveId() != null) {
			bscPerspectiveRepository.findById(savedGoal.getBscPerspectiveId()).ifPresent(perspective -> {
				resultDto.setBscPerspectiveName(perspective.getPerspectiveName());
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
		return goalRepository.findAllForGoalSheet(goalSheetId).stream().map(goal -> {
			GoalDTO dto = goalMapper.toDTO(goal);
			populateDisplayNames(goal, dto);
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
		if (goal.getRatingScaleId() != null) {
			ratingScaleRepository.findById(goal.getRatingScaleId())
					.ifPresent(scale -> {
						dto.setRatingGuideline(formatRatingGuideline(scale));
						dto.setRatingDone(formatRatingGuideline(scale));
						if (goal.getWeightage() != null && scale.getRatingValue() != null) {
							dto.setTotalPercentageAfterRating(
									scale.getRatingValue() / 5.0 * goal.getWeightage());
						}
					});
		}
	}

	@Override
	public GoalDTO updateGoal(Long id, GoalDTO dto) {
		log.info("Updating goal ID: {}", id);

		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));
		requireEditableGoalSheet(goal.getGoalSheetId());
		if (dto.getBscPerspectiveId() == null) {
			throw new IllegalArgumentException("Every goal must be linked to a BSC perspective.");
		}
		if (dto.getStrategicObjectiveId() == null && dto.getOkrId() == null) {
			throw new IllegalArgumentException("Link the goal to a strategic objective or an OKR.");
		}
		if (dto.getStrategicObjectiveId() != null && dto.getOkrId() != null) {
			throw new IllegalArgumentException("Link the goal to either a strategic objective or an OKR, not both.");
		}

		if (dto.getGoalCode() != null && !dto.getGoalCode().equalsIgnoreCase(goal.getGoalCode())) {
			if (goalRepository.existsByGoalCode(dto.getGoalCode())) {
				throw new RuntimeException("Goal code already exists: " + dto.getGoalCode());
			}
		}

		if (dto.getGoalSheetId() != null) {
			GoalSheet goalSheet = requireEditableGoalSheet(dto.getGoalSheetId());
			goal.setGoalSheetId(goalSheet.getId());
		}

		goal.setStrategicObjectiveId(dto.getStrategicObjectiveId() == null ? null
				: strategicObjectiveRepository.findById(dto.getStrategicObjectiveId())
						.orElseThrow(() -> new RuntimeException(
								"Strategic objective not found with ID: " + dto.getStrategicObjectiveId()))
						.getId());
		goal.setOkrId(dto.getOkrId() == null ? null
				: okrRepository.findById(dto.getOkrId())
						.orElseThrow(() -> new RuntimeException("OKR not found with ID: " + dto.getOkrId()))
						.getId());

		if (dto.getBscPerspectiveId() != null) {
			BscPerspective perspective = bscPerspectiveRepository.findById(dto.getBscPerspectiveId())
					.orElseThrow(() -> new RuntimeException("BSC perspective not found with ID: " + dto.getBscPerspectiveId()));
			goal.setBscPerspectiveId(perspective.getId());
		}

		if (dto.getDeadline() != null) {
			goal.setDeadline(dto.getDeadline().isBlank() ? null
					: LocalDateTime.parse(dto.getDeadline(), DATE_FORMATTER));
		}

		goalMapper.updateEntity(dto, goal);

		Goal updatedGoal = goalRepository.save(goal);

		log.info("Goal updated successfully. ID: {}", updatedGoal.getId());

		GoalDTO resultDto = goalMapper.toDTO(updatedGoal);
		populateDisplayNames(updatedGoal, resultDto);
		return resultDto;
	}

	@Override
	public GoalDTO saveGoalSheetGoal(Long goalSheetId, GoalDTO dto) {
		GoalSheet goalSheet = requireEditableGoalSheet(goalSheetId);
		validateGoalSheetEntry(dto);

		Goal goal;
		if (dto.getId() == null) {
			goal = new Goal();
			goal.setGoalSheetId(goalSheet.getId());
			goal.setGoalCode(getNextGoalCode());
			goal.setStatus(com.pms.system.enums.KpiStatus.DRAFT);
			goal.setActive(true);
		} else {
			goal = goalRepository.findById(dto.getId())
					.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
			if (!goalSheetId.equals(goal.getGoalSheetId())) {
				throw new IllegalArgumentException("The selected goal does not belong to this goal sheet.");
			}
		}

		BigDecimal currentWeightage = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(goalSheetId).stream()
				.filter(existingGoal -> !existingGoal.getId().equals(goal.getId()))
				.map(existingGoal -> existingGoal.getWeightage() == null
						? BigDecimal.ZERO : BigDecimal.valueOf(existingGoal.getWeightage()))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		if (currentWeightage.add(BigDecimal.valueOf(dto.getWeightage()))
				.compareTo(BigDecimal.valueOf(100)) > 0) {
			throw new IllegalArgumentException("Total goal weightage cannot exceed 100%. Remaining weightage: "
					+ BigDecimal.valueOf(100).subtract(currentWeightage).stripTrailingZeros().toPlainString() + "%.");
		}

		goal.setGoalTitle(dto.getGoalTitle().trim());
		goal.setMeasures(dto.getMeasures().trim());
		goal.setTarget(dto.getTarget().trim());
		goal.setWeightage(dto.getWeightage());
		goal.setProgressPercentage(dto.getProgressPercentage() == null ? 0.0 : dto.getProgressPercentage());
		goal.setRemarks(dto.getRemarks());
		goal.setAssignedEmployeeId(dto.getAssignedEmployeeId());

		if (dto.getRatingScaleId() != null) {
			RatingScale ratingScale = ratingScaleRepository.findById(dto.getRatingScaleId())
					.filter(scale -> Boolean.TRUE.equals(scale.getActive()))
					.orElseThrow(() -> new IllegalArgumentException("Select an active rating scale."));
			goal.setRatingScaleId(ratingScale.getId());
			goal.setRatingGuideline(formatRatingGuideline(ratingScale));
		}

		Goal savedGoal = goalRepository.save(goal);
		goalSheet.setTotalWeightage(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(goalSheetId).stream()
				.map(existingGoal -> existingGoal.getWeightage() == null
						? BigDecimal.ZERO : BigDecimal.valueOf(existingGoal.getWeightage()))
				.reduce(BigDecimal.ZERO, BigDecimal::add).doubleValue());
		goalSheetRepository.save(goalSheet);

		GoalDTO result = goalMapper.toDTO(savedGoal);
		populateDisplayNames(savedGoal, result);
		return result;
	}

	@Override
	public void updateGoalRating(Long goalSheetId, Long goalId, Long ratingScaleId) {
		GoalSheet goalSheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		if (goalSheet.getStatus() != ApplicationStatus.ACCEPTED
				&& goalSheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
			throw new IllegalStateException("Goals can only be rated after the employee accepts the goal sheet.");
		}

		Goal goal = goalRepository.findById(goalId)
				.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
		if (!goalSheetId.equals(goal.getGoalSheetId())) {
			throw new IllegalArgumentException("The selected goal does not belong to this goal sheet.");
		}
		if (goal.getStatus() != com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED
				&& goal.getStatus() != com.pms.system.enums.KpiStatus.COMPLETED) {
			throw new IllegalStateException("A goal can be rated after the employee submits it for supervisor review.");
		}

		RatingScale ratingScale = ratingScaleRepository.findById(ratingScaleId)
				.filter(scale -> Boolean.TRUE.equals(scale.getActive()))
				.orElseThrow(() -> new IllegalArgumentException("Select an active rating."));
		goal.setRatingScaleId(ratingScale.getId());
		goal.setRatingGuideline(formatRatingGuideline(ratingScale));
		goalRepository.save(goal);
	}

	@Override
	public void updateGoalCompletion(Long goalSheetId, Long goalId, Double completionPercentage) {
		if (completionPercentage == null || completionPercentage < 0 || completionPercentage > 100) {
			throw new IllegalArgumentException("Completion must be between 0 and 100.");
		}

		GoalSheet goalSheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new IllegalArgumentException("Goal sheet not found."));
		if (goalSheet.getStatus() != ApplicationStatus.ACCEPTED
				&& goalSheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
			throw new IllegalStateException("Completion can only be updated after the goal sheet is accepted.");
		}

		Goal goal = goalRepository.findById(goalId)
				.orElseThrow(() -> new IllegalArgumentException("Goal not found."));
		if (!goalSheetId.equals(goal.getGoalSheetId())) {
			throw new IllegalArgumentException("The selected goal does not belong to this goal sheet.");
		}
		if (goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED
				|| goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETED) {
			throw new IllegalStateException("This goal is locked while completion is under review or approved.");
		}

		goal.setProgressPercentage(completionPercentage);
		goalRepository.save(goal);
	}

	private void validateGoalSheetEntry(GoalDTO dto) {
		if (dto.getGoalTitle() == null || dto.getGoalTitle().isBlank()) {
			throw new IllegalArgumentException("Enter an objective.");
		}
		if (dto.getMeasures() == null || dto.getMeasures().isBlank()) {
			throw new IllegalArgumentException("Enter the measures for this objective.");
		}
		if (dto.getTarget() == null || dto.getTarget().isBlank()) {
			throw new IllegalArgumentException("Enter a target for this objective.");
		}
		if (dto.getGoalTitle().length() > 200 || dto.getMeasures().length() > 500
				|| dto.getTarget().length() > 500 || (dto.getRemarks() != null && dto.getRemarks().length() > 1000)) {
			throw new IllegalArgumentException("One or more goal fields exceed the allowed length.");
		}
		if (dto.getWeightage() == null || dto.getWeightage() < 0 || dto.getWeightage() > 100) {
			throw new IllegalArgumentException("Weightage must be between 0 and 100.");
		}
		if (dto.getProgressPercentage() != null
				&& (dto.getProgressPercentage() < 0 || dto.getProgressPercentage() > 100)) {
			throw new IllegalArgumentException("Completion must be between 0 and 100.");
		}
		if (dto.getAssignedEmployeeId() != null && !employeeRepository.existsById(dto.getAssignedEmployeeId())) {
			throw new IllegalArgumentException("Select a valid employee for this objective.");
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
		if (employeeId == null || employeeRepository.findById(employeeId).isEmpty()) {
			log.warn("Skipping goal completion notification because employee {} does not exist", employeeId);
			return;
		}
		NotificationDTO notification = new NotificationDTO();
		notification.setNotificationCode("NTF" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		notification.setEmployeeId(employeeId);
		notification.setNotificationType("GOAL_APPROVAL");
		notification.setSubject(subject);
		notification.setMessage(message + " Goal sheet: " + sheetTitle);
		notification.setLink(link);
		notification.setPriority("HIGH");
		notificationService.createNotification(notification);
	}

	@Override
	public void deactivateGoal(Long id) {
		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));
		goal.setActive(false);
		goalRepository.save(goal);
		log.info("Goal deactivated successfully. ID: {}", id);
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
		if (goalSheet.getStatus() != ApplicationStatus.DRAFT
				&& goalSheet.getStatus() != ApplicationStatus.REVISION_REQUESTED) {
			throw new IllegalStateException("Goals can only be changed while the goal sheet is a draft or revision is requested.");
		}
		return goalSheet;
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
}
