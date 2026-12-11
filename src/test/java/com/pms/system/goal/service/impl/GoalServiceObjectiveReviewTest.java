package com.pms.system.goal.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.enums.GoalReviewStatus;
import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.goal.service.impl.GoalServiceImpl;
import com.pms.system.goalsheet.GoalSheetApprovalRoutingService;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformanceCycleAppraisalPeriod;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.mapper.GoalMapper;
import com.pms.system.pms.repository.BscPerspectiveRepository;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalRatingSubmissionRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.OkrRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;
import com.pms.system.pms.repository.TaskRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class GoalServiceObjectiveReviewTest {

	@Mock
	private GoalRepository goalRepository;
	@Mock
	private GoalRatingSubmissionRepository goalRatingSubmissionRepository;
	@Mock
	private GoalSheetApprovalRoutingService approvalRoutingService;
	@Mock
	private GoalSheetRepository goalSheetRepository;
	@Mock
	private PerformanceCycleRepository performanceCycleRepository;
	@Mock
	private TaskRepository taskRepository;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private RatingScaleRepository ratingScaleRepository;
	@Mock
	private StrategicObjectiveRepository strategicObjectiveRepository;
	@Mock
	private OkrRepository okrRepository;
	@Mock
	private BscPerspectiveRepository bscPerspectiveRepository;
	@Mock
	private GoalMapper goalMapper;
	@Mock
	private AuditLogService auditLogService;
	@Mock
	private UserRepository userRepository;
	@Mock
	private NotificationService notificationService;

	@InjectMocks
	private GoalServiceImpl goalService;

	@BeforeEach
	void setUpDefaultAnnualRatingWindow() {
		lenient().when(performanceCycleRepository.findById(100L))
				.thenReturn(Optional.of(cycleWithOpenPeriods(AppraisalCycleType.ANNUAL)));
	}

	@Test
	void acceptingLastObjectiveAcceptsSheetAndLocksObjective() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.PENDING);
		goal.setWeightage(100.0);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(goal));

		goalService.acceptGoalObjective(1L, 2L);

		assertEquals(GoalReviewStatus.ACCEPTED, goal.getEmployeeReviewStatus());
		assertEquals(ApplicationStatus.ACCEPTED, sheet.getStatus());
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void finalObjectiveAcceptanceRejectsIncompleteWeightageWithoutChangingState() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.PENDING);
		goal.setWeightage(99.99);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(goal));

		assertThrows(IllegalStateException.class, () -> goalService.acceptGoalObjective(1L, 2L));

		assertEquals(GoalReviewStatus.PENDING, goal.getEmployeeReviewStatus());
		assertEquals(ApplicationStatus.APPROVED, sheet.getStatus());
		org.mockito.Mockito.verify(goalRepository, org.mockito.Mockito.never()).save(goal);
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void acceptingOneOfSeveralObjectivesLeavesSheetOpenForPointwiseReview() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal acceptedGoal = goal(GoalReviewStatus.PENDING);
		Goal pendingGoal = goal(GoalReviewStatus.PENDING);
		pendingGoal.setId(3L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(acceptedGoal));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(acceptedGoal, pendingGoal));

		goalService.acceptGoalObjective(1L, 2L);

		assertEquals(GoalReviewStatus.ACCEPTED, acceptedGoal.getEmployeeReviewStatus());
		assertEquals(GoalReviewStatus.PENDING, pendingGoal.getEmployeeReviewStatus());
		assertEquals(ApplicationStatus.APPROVED, sheet.getStatus());
	}

	@Test
	void returningObjectiveRequiresReasonAndRecordsRevisionState() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		sheet.setSupervisorId(7L);
		sheet.setSheetTitle("Annual goals");
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(new Employee()));

		assertThrows(IllegalArgumentException.class,
				() -> goalService.requestGoalObjectiveRevision(1L, 2L, "  "));
		goalService.requestGoalObjectiveRevision(1L, 2L, "Please clarify the target.");

		assertEquals(GoalReviewStatus.REVISION_REQUESTED, goal.getEmployeeReviewStatus());
		assertEquals("Please clarify the target.", goal.getEmployeeReviewComments());
		assertEquals(ApplicationStatus.APPROVED, sheet.getStatus());
		ArgumentCaptor<NotificationDTO> notificationCaptor = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(notificationService).createNotification(notificationCaptor.capture());
		assertEquals(7L, notificationCaptor.getValue().getEmployeeId());
		assertEquals("Objective returned for revision", notificationCaptor.getValue().getSubject());
	}

	@Test
	void acceptedObjectiveCannotBeEdited() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		assertThrows(IllegalStateException.class, () -> goalService.saveGoalSheetGoal(1L, update));
	}

	@Test
	void acceptedObjectiveCanBeEditedAndReopenedDuringMidYearReview() {
		GoalSheet sheet = sheet(ApplicationStatus.IN_PROGRESS);
		sheet.setPerformanceCycleId(42L);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setGoalTitle("Original objective");
		goal.setBscPerspectiveId(1L);
		goal.setMeasures("Original measure");
		goal.setTarget("Original target");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(performanceCycleRepository.findById(42L))
				.thenReturn(Optional.of(midYearCycle()));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(any(Goal.class))).thenReturn(new GoalDTO());

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		useValidPerspective(update);
		update.setGoalTitle("Updated objective");
		update.setMeasures("Updated measure");
		update.setTarget("Updated target");

		goalService.saveGoalSheetGoal(1L, update);

		assertEquals("Updated objective", goal.getGoalTitle());
		assertEquals(GoalReviewStatus.PENDING, goal.getEmployeeReviewStatus());
		assertTrue(goal.getRevisionHistory().contains("Objective: Original objective"));
		assertEquals(ApplicationStatus.APPROVED, sheet.getStatus());
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void newObjectiveCanBeAddedDuringMidYearReviewAndReopensAcceptedSheet() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setPerformanceCycleId(42L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(performanceCycleRepository.findById(42L))
				.thenReturn(Optional.of(midYearCycle()));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(any(Goal.class))).thenReturn(new GoalDTO());

		GoalDTO newGoal = new GoalDTO();
		useValidPerspective(newGoal);
		newGoal.setGoalTitle("New objective");
		newGoal.setMeasures("New measure");
		newGoal.setTarget("New target");

		goalService.saveGoalSheetGoal(1L, newGoal);

		ArgumentCaptor<Goal> savedGoal = ArgumentCaptor.forClass(Goal.class);
		verify(goalRepository).save(savedGoal.capture());
		assertEquals(GoalReviewStatus.PENDING, savedGoal.getValue().getEmployeeReviewStatus());
		assertEquals(ApplicationStatus.APPROVED, sheet.getStatus());
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void acceptedObjectiveCanBeSoftDeletedDuringMidYearReview() {
		GoalSheet sheet = sheet(ApplicationStatus.IN_PROGRESS);
		sheet.setPerformanceCycleId(42L);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(performanceCycleRepository.findById(42L))
				.thenReturn(Optional.of(midYearCycle()));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		goalService.deleteGoalSheetGoal(1L, 2L);

		org.junit.jupiter.api.Assertions.assertFalse(goal.getActive());
		verify(goalRepository).save(goal);
	}

	@Test
	void objectiveCannotBeDeletedOutsideDraftRevisionOrMidYearReview() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setPerformanceCycleId(42L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(performanceCycleRepository.findById(42L))
				.thenReturn(Optional.of(cycle(PerformanceCycleStatus.IN_PROGRESS)));

		assertThrows(IllegalStateException.class, () -> goalService.deleteGoalSheetGoal(1L, 2L));

		verify(goalRepository, never()).save(any(Goal.class));
	}

	@Test
	void savingReturnedObjectiveResetsItForEmployeeReview() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.REVISION_REQUESTED);
		goal.setGoalTitle("Original objective");
		goal.setMeasures("Original measure");
		goal.setTarget("Original target");
		goal.setVersionNumber(2);
		goal.setEmployeeReviewComments("Old feedback");
		goal.setEmployeeReviewedAt(LocalDateTime.now());
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		useValidPerspective(update);
		update.setGoalTitle("Updated objective");
		update.setMeasures("Revised measure");
		update.setTarget("Revised target");
		update.setStartDate("2026-01-01T09:00");
		update.setDeadline("2026-12-31T17:00");
		update.setUnit("Percent");
		update.setSubMilestones("Q1 baseline\nQ2 review");
		update.setBaseline("Previous quarter");
		update.setCalculationMethod("HIGHER_IS_BETTER");
		update.setEvidenceSource("ERP report");
		update.setBlockers("Data delay");
		goalService.saveGoalSheetGoal(1L, update);

		assertEquals(GoalReviewStatus.PENDING, goal.getEmployeeReviewStatus());
		assertEquals(3, goal.getVersionNumber());
		assertTrue(goal.getRevisionHistory().contains("Version 2"));
		assertTrue(goal.getRevisionHistory().contains("Objective: Original objective"));
		assertTrue(goal.getRevisionHistory().contains("Revision reason: Old feedback"));
		assertEquals(LocalDateTime.of(2026, 1, 1, 9, 0), goal.getStartDate());
		assertEquals(LocalDateTime.of(2026, 12, 31, 17, 0), goal.getDeadline());
		assertEquals("Percent", goal.getUnit());
		assertEquals("Q1 baseline\nQ2 review", goal.getSubMilestones());
		assertEquals("Previous quarter", goal.getBaseline());
		assertEquals("HIGHER_IS_BETTER", goal.getCalculationMethod());
		assertEquals("ERP report", goal.getEvidenceSource());
		assertEquals("Data delay", goal.getBlockers());
		assertEquals("Old feedback", goal.getEmployeeReviewComments());
		org.junit.jupiter.api.Assertions.assertNotNull(goal.getEmployeeReviewedAt());
	}

	@Test
	void weightedScoreUsesRatingAndNormalizesPercentageWeightage() {
		Goal percentageGoal = goal(GoalReviewStatus.ACCEPTED);
		percentageGoal.setGoalSheetId(1L);
		percentageGoal.setWeightage(30.0);
		percentageGoal.setRatingScaleId(4L);
		Goal fractionGoal = goal(GoalReviewStatus.ACCEPTED);
		fractionGoal.setId(3L);
		fractionGoal.setGoalSheetId(1L);
		fractionGoal.setWeightage(0.3);
		fractionGoal.setRatingScaleId(4L);
		RatingScale rating = new RatingScale();
		rating.setId(4L);
		rating.setRatingValue(4.0);

		when(goalRepository.findAllForGoalSheet(1L)).thenReturn(List.of(percentageGoal, fractionGoal));
		when(goalMapper.toDTO(percentageGoal)).thenReturn(new GoalDTO());
		when(goalMapper.toDTO(fractionGoal)).thenReturn(new GoalDTO());
		when(ratingScaleRepository.findById(4L)).thenReturn(Optional.of(rating));

		List<GoalDTO> goals = goalService.getByGoalSheetId(1L);

		assertEquals(1.2, goals.get(0).getWeightedScore(), 0.0001);
		assertEquals(1.2, goals.get(1).getWeightedScore(), 0.0001);
	}

	@Test
	void individualWeightedScoreUsesAppraiserRatingInsteadOfSelfRating() {
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setGoalSheetId(1L);
		goal.setWeightage(20.0);
		goal.setRatingScaleId(4L);
		goal.setSelfRatingScaleId(5L);

		RatingScale appraiserRating = new RatingScale();
		appraiserRating.setId(4L);
		appraiserRating.setRatingValue(1.0);
		RatingScale selfRating = new RatingScale();
		selfRating.setId(5L);
		selfRating.setRatingValue(5.0);

		when(goalRepository.findAllForGoalSheet(1L)).thenReturn(List.of(goal));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());
		when(ratingScaleRepository.findById(4L)).thenReturn(Optional.of(appraiserRating));
		when(ratingScaleRepository.findById(5L)).thenReturn(Optional.of(selfRating));

		GoalDTO result = goalService.getByGoalSheetId(1L).get(0);

		assertEquals(0.2, result.getWeightedScore(), 0.0001);
		assertEquals("5", result.getSelfRatingDone());
	}

	@Test
	void appraiserCannotRateObjectiveBeforeEmployeeAcceptsIt() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.PENDING);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		goal.setSelfRatingScaleId(10L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByIdForRatingUpdate(2L)).thenReturn(Optional.of(goal));

		assertThrows(IllegalStateException.class, () -> goalService.updateGoalRating(1L, 2L, 11L, "RATER01"));

		org.mockito.Mockito.verify(goalRepository, org.mockito.Mockito.never()).save(goal);
	}

	@Test
	void appraiserCanRateAfterEmployeeAcceptsTheGoalSheet() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setGoalTitle("Improve service quality");
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		goal.setSelfRatingScaleId(9L);
		RatingScale scale = ratingScale();
		User rater = new User();
		rater.setId(12L);
		rater.setFirstname("Rater");
		rater.setLastname("Example");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByIdForRatingUpdate(2L)).thenReturn(Optional.of(goal));
		when(ratingScaleRepository.findById(10L)).thenReturn(Optional.of(scale));
		when(userRepository.findByUsername("RATER01")).thenReturn(Optional.of(rater));

		goalService.updateGoalRating(1L, 2L, 10L, "RATER01");

		assertEquals(10L, goal.getRatingScaleId());
		verify(goalRepository).save(goal);
		ArgumentCaptor<AuditLogDTO> auditCaptor = ArgumentCaptor.forClass(AuditLogDTO.class);
		verify(auditLogService).createAuditLog(auditCaptor.capture());
		AuditLogDTO audit = auditCaptor.getValue();
		assertEquals(12L, audit.getUserId());
		assertEquals("RATER01", audit.getUsername());
		assertEquals(AuditActionType.SUBMITTED, audit.getActionType());
		assertEquals(AuditEntityType.GOAL_SHEET, audit.getEntityType());
		assertEquals(1L, audit.getEntityId());
		assertTrue(audit.getDetails().contains("Rater Example (RATER01)"));
		assertTrue(audit.getDetails().contains("Improve service quality"));
		assertTrue(audit.getDetails().contains("4 - Exceeds expectations"));
	}

	@Test
	void appraiserCannotRateOutsideTheSelectedCyclesRatingWindow() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setPerformanceCycleId(42L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(performanceCycleRepository.findById(42L))
				.thenReturn(Optional.of(cycle(AppraisalCycleType.ANNUAL, PerformanceCycleStatus.MID_YEAR_REVIEW)));

		assertThrows(IllegalStateException.class, () -> goalService.updateGoalRating(1L, 2L, 10L, "RATER01"));

		verify(goalRepository, never()).findByIdForRatingUpdate(2L);
	}

	@Test
	void appraiserCanRateIndividualGoalAfterSheetSubmission() {
		GoalSheet sheet = sheet(ApplicationStatus.IN_PROGRESS);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setStatus(com.pms.system.enums.KpiStatus.COMPLETED);
		goal.setSelfRatingScaleId(9L);
		RatingScale scale = ratingScale();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByIdForRatingUpdate(2L)).thenReturn(Optional.of(goal));
		when(ratingScaleRepository.findById(10L)).thenReturn(Optional.of(scale));

		goalService.updateGoalRating(1L, 2L, 10L, "RATER01");

		assertEquals(10L, goal.getRatingScaleId());
		verify(goalRepository).save(goal);
	}

	@Test
	void eachRaterCanSubmitOnceAndAnotherAuthorityCanRateAfterward() {
		GoalSheet sheet = sheet(ApplicationStatus.IN_PROGRESS);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setStatus(com.pms.system.enums.KpiStatus.COMPLETED);
		goal.setSelfRatingScaleId(9L);
		RatingScale scale = ratingScale();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByIdForRatingUpdate(2L)).thenReturn(Optional.of(goal));
		when(ratingScaleRepository.findById(10L)).thenReturn(Optional.of(scale));

		goalService.updateGoalRating(1L, 2L, 10L, "BRANCH01");

		when(goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(2L, "BRANCH01")).thenReturn(true);
		assertThrows(IllegalStateException.class,
				() -> goalService.updateGoalRating(1L, 2L, 11L, "branch01"));

		goalService.updateGoalRating(1L, 2L, 10L, "CHIEF01");

		assertEquals(10L, goal.getRatingScaleId());
		verify(goalRepository, org.mockito.Mockito.times(2)).save(goal);
		verify(goalRatingSubmissionRepository, org.mockito.Mockito.times(2))
				.save(any(com.pms.system.pms.entity.GoalRatingSubmission.class));
		verify(auditLogService, org.mockito.Mockito.times(2)).createAuditLog(any(AuditLogDTO.class));
	}

	@Test
	void executiveGoalAppraiserAssignmentIsPreservedWhenGoalIsEditedWithoutAssignmentField() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		sheet.setTemplateCode("STANDARD");
		Goal goal = goal(GoalReviewStatus.PENDING);
		goal.setBscPerspectiveId(1L);
		goal.setAssignedEmployeeId(30L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());
		when(employeeRepository.findDesignationNameByEmployeeId(3L)).thenReturn(Optional.of("Chief Executive Officer"));
		when(employeeRepository.findDesignationNameByEmployeeId(30L))
				.thenReturn(Optional.of("Chief Financial Officer"));
		when(employeeRepository.existsById(30L)).thenReturn(true);

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		useValidPerspective(update);
		update.setGoalTitle("Portfolio growth");
		update.setMeasures("FY delivery");
		update.setTarget("Grow 8%");

		goalService.saveGoalSheetGoal(1L, update);

		assertEquals(30L, goal.getAssignedEmployeeId());
		verify(goalRepository).save(goal);
	}

	@Test
	void executiveAppraiserAssignmentSurvivesGoalEditorSaveWithoutAssignmentField() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		sheet.setTemplateCode("STANDARD");
		Goal goal = goal(GoalReviewStatus.PENDING);
		goal.setBscPerspectiveId(1L);
		goal.setAssignedEmployeeId(30L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());
		when(employeeRepository.findDesignationNameByEmployeeId(3L)).thenReturn(Optional.of("Chief Executive Officer"));
		when(employeeRepository.findDesignationNameByEmployeeId(30L))
				.thenReturn(Optional.of("Chief Financial Officer"));
		when(employeeRepository.existsById(30L)).thenReturn(true);

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		useValidPerspective(update);
		update.setGoalTitle("Portfolio growth");
		update.setMeasures("FY delivery");
		update.setTarget("Grow 8%");

		goalService.updateGoal(2L, update);

		assertEquals(30L, goal.getAssignedEmployeeId());
		verify(goalRepository).save(goal);
	}

	@Test
	void corporateKpiRatingCannotChangeAfterResultsAreSubmittedForBoardReview() {
		GoalSheet sheet = sheet(ApplicationStatus.IN_PROGRESS);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		sheet.setCorporateResultsSubmittedAt(LocalDateTime.now());
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));

		assertThrows(IllegalStateException.class, () -> goalService.updateGoalRating(1L, 2L, 10L, "RATER01"));
		assertThrows(IllegalStateException.class,
				() -> goalService.updateCorporateGoalResult(1L, 2L, "Updated actual", "Updated evidence", null));

		org.mockito.Mockito.verify(goalRepository, org.mockito.Mockito.never()).save(org.mockito.ArgumentMatchers.any());
	}

	@Test
	void submittingForAppraisalRequiresCompletionAndSelfRatingForEveryObjective() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		Goal completedGoal = goal(GoalReviewStatus.ACCEPTED);
		completedGoal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		completedGoal.setSelfRatingScaleId(10L);
		Goal incompleteGoal = goal(GoalReviewStatus.ACCEPTED);
		incompleteGoal.setId(3L);
		incompleteGoal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		Goal missingCompletionGoal = goal(GoalReviewStatus.ACCEPTED);
		missingCompletionGoal.setId(4L);
		incompleteGoal.setSelfRatingScaleId(10L);
		missingCompletionGoal.setSelfRatingScaleId(10L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(completedGoal, incompleteGoal, missingCompletionGoal));

		assertThrows(IllegalStateException.class, () -> goalService.submitGoalSheetForAppraisal(1L));

		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void submittingCompletedSheetForAppraisalMovesItToProgressAndNotifiesInitialAuthority() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setCreatedBy("SETTER001");
		sheet.setSheetTitle("Annual goals");
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setStatus(com.pms.system.enums.KpiStatus.COMPLETED);
		goal.setProgressPercentage(100.0);
		goal.setSelfRatingScaleId(10L);
		Employee authority = new Employee();
		authority.setId(7L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(goal));
		when(employeeRepository.findDesignationNameByEmployeeId(3L)).thenReturn(Optional.of("Analyst"));
		Employee subject = new Employee();
		subject.setId(3L);
		when(employeeRepository.findById(3L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(authority));
		when(approvalRoutingService.getInitialAuthority(subject)).thenReturn(authority);
		when(employeeRepository.existsById(7L)).thenReturn(true);

		goalService.submitGoalSheetForAppraisal(1L);

		assertEquals(ApplicationStatus.IN_PROGRESS, sheet.getStatus());
		assertEquals(7L, sheet.getSupervisorId());
		verify(goalSheetRepository).save(sheet);
		ArgumentCaptor<NotificationDTO> notificationCaptor = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(notificationService).createNotification(notificationCaptor.capture());
		assertEquals(7L, notificationCaptor.getValue().getEmployeeId());
		assertEquals("Goal sheet appraisal action required", notificationCaptor.getValue().getSubject());
	}

	@Test
	void savingCorporateAssessmentPersistsManualActualScoreAndRationale() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());
		when(employeeRepository.existsById(99L)).thenReturn(true);
		when(employeeRepository.findDesignationNameByEmployeeId(99L)).thenReturn(Optional.of("Director"));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Portfolio growth");
		update.setMeasures("FY delivery");
		update.setTarget("Grow 8%");
		update.setActualValue("7.5%");
		update.setManualScore(new BigDecimal("4.25"));
		update.setRationale("Exceeded target.");
		update.setAssignedEmployeeId(99L);
		goalService.saveGoalSheetGoal(1L, update);

		assertEquals("7.5%", goal.getActualValue());
		assertEquals(new BigDecimal("4.25"), goal.getManualScore());
		assertEquals("Exceeded target.", goal.getRationale());
	}

	@Test
	void corporateObjectiveCanBeSavedWithoutScheduleOrBscFieldsAndPreservesExistingDetails() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		sheet.setEmployeeId(null);
		Goal goal = goal(GoalReviewStatus.PENDING);
		goal.setBscPerspectiveId(1L);
		goal.setStartDate(LocalDateTime.of(2026, 1, 1, 9, 0));
		goal.setDeadline(LocalDateTime.of(2026, 12, 31, 17, 0));
		goal.setUnit("Percent");
		goal.setSubMilestones("Q1 review");
		goal.setBaseline("Prior year");
		goal.setCalculationMethod("HIGHER_IS_BETTER");
		goal.setEvidenceSource("Finance report");
		goal.setBlockers("Data availability");
		goal.setActualValueMinimum(new BigDecimal("1"));
		goal.setActualValueMaximum(new BigDecimal("100"));
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());
		when(employeeRepository.existsById(99L)).thenReturn(true);
		when(employeeRepository.findDesignationNameByEmployeeId(99L)).thenReturn(Optional.of("Director"));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Portfolio growth");
		update.setMeasures("FY delivery");
		update.setTarget("Grow 8%");
		update.setWeightageBreakdown("100%");
		update.setActualValue("50");
		update.setAssignedEmployeeId(99L);

		goalService.saveGoalSheetGoal(1L, update);

		assertEquals(1L, goal.getBscPerspectiveId());
		assertEquals(LocalDateTime.of(2026, 1, 1, 9, 0), goal.getStartDate());
		assertEquals(LocalDateTime.of(2026, 12, 31, 17, 0), goal.getDeadline());
		assertEquals("Percent", goal.getUnit());
		assertEquals("Q1 review", goal.getSubMilestones());
		assertEquals("Prior year", goal.getBaseline());
		assertEquals("HIGHER_IS_BETTER", goal.getCalculationMethod());
		assertEquals("Finance report", goal.getEvidenceSource());
		assertEquals("Data availability", goal.getBlockers());
		assertEquals(new BigDecimal("1"), goal.getActualValueMinimum());
		assertEquals(new BigDecimal("100"), goal.getActualValueMaximum());
	}

	@Test
	void corporateKpiAchievementPercentageUsesNumericActualAndTarget() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal goal = goal(GoalReviewStatus.PENDING);
		goal.setTarget("8%");
		goal.setActualValue("7.5%");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findAllForGoalSheet(1L)).thenReturn(List.of(goal));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());

		List<GoalDTO> goals = goalService.getByGoalSheetId(1L);

		assertEquals(new BigDecimal("93.75"), goals.get(0).getAchievementPercentage());
	}

	@Test
	void corporateKpiAchievementPercentageIsNotDerivedFromNarrativeValuesOrZeroTarget() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal narrativeGoal = goal(GoalReviewStatus.PENDING);
		narrativeGoal.setTarget("Grow revenue by 8%");
		narrativeGoal.setActualValue("7.5 percent growth");
		Goal zeroTargetGoal = goal(GoalReviewStatus.PENDING);
		zeroTargetGoal.setTarget("0");
		zeroTargetGoal.setActualValue("5");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findAllForGoalSheet(1L)).thenReturn(List.of(narrativeGoal, zeroTargetGoal));
		when(goalMapper.toDTO(any(Goal.class))).thenAnswer(invocation -> new GoalDTO());

		List<GoalDTO> goals = goalService.getByGoalSheetId(1L);

		assertEquals(null, goals.get(0).getAchievementPercentage());
		assertEquals(null, goals.get(1).getAchievementPercentage());
	}

	@Test
	void savingObjectiveStoresMultipleMeasuresTargetsAndWeightagesAsOneObjective() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		useValidPerspective(update);
		update.setGoalTitle("Improve service delivery");
		update.setMeasures("Resolve cases\nImprove satisfaction");
		update.setTarget("90% resolved on time\nRaise satisfaction to 4.5");
		update.setWeightageBreakdown("30%\n70%");

		goalService.saveGoalSheetGoal(1L, update);

		assertEquals("Resolve cases\nImprove satisfaction", goal.getMeasures());
		assertEquals("90% resolved on time\nRaise satisfaction to 4.5", goal.getTarget());
		assertEquals("30%\n70%", goal.getWeightageBreakdown());
		assertEquals(100.0, goal.getWeightage());
	}

	@Test
	void savingObjectiveRejectsUnmatchedMeasureAndTargetLines() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		useValidPerspective(update);
		update.setGoalTitle("Improve service delivery");
		update.setMeasures("Resolve cases\nImprove satisfaction");
		update.setTarget("90% resolved on time");
		update.setWeightageBreakdown("30%\n70%");

		assertThrows(IllegalArgumentException.class, () -> goalService.saveGoalSheetGoal(1L, update));
	}

	@Test
	void savingObjectiveRejectsUnsupportedCalculationMethod() {
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet(ApplicationStatus.DRAFT)));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal(GoalReviewStatus.PENDING)));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		useValidPerspective(update);
		update.setGoalTitle("Improve service delivery");
		update.setMeasures("Resolve cases");
		update.setTarget("90% resolved on time");
		update.setCalculationMethod("UNSUPPORTED");

		assertThrows(IllegalArgumentException.class, () -> goalService.saveGoalSheetGoal(1L, update));
	}

	@Test
	void savingObjectiveRejectsGoalMetadataLongerThanDatabaseColumns() {
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet(ApplicationStatus.DRAFT)));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal(GoalReviewStatus.PENDING)));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		useValidPerspective(update);
		update.setGoalTitle("Improve service delivery");
		update.setMeasures("Resolve cases");
		update.setTarget("90% resolved on time");
		update.setBlockers("x".repeat(1001));

		assertThrows(IllegalArgumentException.class, () -> goalService.saveGoalSheetGoal(1L, update));
	}

	@Test
	void savingObjectiveRequiresAnActiveBscPerspective() {
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet(ApplicationStatus.DRAFT)));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal(GoalReviewStatus.PENDING)));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Improve service delivery");
		update.setMeasures("Resolve cases");
		update.setTarget("90% resolved on time");
		update.setDeadline("2026-12-31T17:00");

		assertThrows(IllegalArgumentException.class, () -> goalService.saveGoalSheetGoal(1L, update));
	}

	@Test
	void savingObjectiveRejectsInactiveBscPerspective() {
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet(ApplicationStatus.DRAFT)));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal(GoalReviewStatus.PENDING)));
		when(bscPerspectiveRepository.findById(1L)).thenReturn(Optional.of(BscPerspective.builder()
				.id(1L)
				.perspectiveName("Financial")
				.active(false)
				.build()));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setBscPerspectiveId(1L);
		update.setGoalTitle("Improve service delivery");
		update.setMeasures("Resolve cases");
		update.setTarget("90% resolved on time");
		update.setDeadline("2026-12-31T17:00");

		assertThrows(IllegalArgumentException.class, () -> goalService.saveGoalSheetGoal(1L, update));
	}

	@Test
	void savingObjectiveRejectsDueDateBeforeStartDate() {
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet(ApplicationStatus.DRAFT)));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal(GoalReviewStatus.PENDING)));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Improve service delivery");
		update.setMeasures("Resolve cases");
		update.setTarget("90% resolved on time");
		update.setStartDate("2026-12-31T17:00");
		update.setDeadline("2026-01-01T09:00");

		assertThrows(IllegalArgumentException.class, () -> goalService.saveGoalSheetGoal(1L, update));
	}

	@Test
	void acceptedObjectiveCanBeSelfAssessedBeforeOtherObjectivesAreAccepted() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		RatingScale scale = ratingScale();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(ratingScaleRepository.findById(10L)).thenReturn(Optional.of(scale));

		goalService.updateGoalSelfAssessment(1L, 2L, 10L, "On track.");

		assertEquals(10L, goal.getSelfRatingScaleId());
		assertEquals("On track.", goal.getSelfFeedback());
		verify(goalRepository).save(goal);
	}

	@Test
	void selfAssessmentCannotBeSubmittedOutsideTheSelectedCyclesRatingWindow() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setPerformanceCycleId(42L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(performanceCycleRepository.findById(42L))
				.thenReturn(Optional.of(cycle(AppraisalCycleType.MID_YEAR, PerformanceCycleStatus.APPRAISAL_OPEN)));

		assertThrows(IllegalStateException.class,
				() -> goalService.updateGoalSelfAssessment(1L, 2L, 10L, "On track."));

		verify(goalRepository, never()).findById(2L);
	}

	@Test
	void selfAssessmentCannotBeChangedAfterFirstSave() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setSelfRatingScaleId(10L);
		goal.setSelfFeedback("Original feedback");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		assertThrows(IllegalStateException.class,
				() -> goalService.updateGoalSelfAssessment(1L, 2L, 11L, "Changed feedback"));

		assertEquals(10L, goal.getSelfRatingScaleId());
		assertEquals("Original feedback", goal.getSelfFeedback());
		org.mockito.Mockito.verify(goalRepository, org.mockito.Mockito.never()).save(goal);
	}

	@Test
	void appraiserCannotRateBeforeSelfAssessment() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByIdForRatingUpdate(2L)).thenReturn(Optional.of(goal));

		assertThrows(IllegalStateException.class,
				() -> goalService.updateGoalRating(1L, 2L, 10L, "RATER01"));

		verify(goalRepository).findByIdForRatingUpdate(2L);
		verify(goalRepository, never()).save(any(Goal.class));
	}

	@Test
	void selfAssessmentCannotBeSavedAfterAppraiserRating() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setRatingScaleId(11L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		assertThrows(IllegalStateException.class,
				() -> goalService.updateGoalSelfAssessment(1L, 2L, 10L, "On track."));

		assertNull(goal.getSelfRatingScaleId());
		verify(goalRepository, never()).save(any(Goal.class));
	}

	@Test
	void acceptedObjectiveCanUpdateCompletionBeforeOtherObjectivesAreAccepted() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setProgressPercentage(20.0);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		goalService.updateGoalCompletion(1L, 2L, 80.0);

		assertEquals(80.0, goal.getProgressPercentage());
		org.junit.jupiter.api.Assertions.assertNotNull(goal.getEmployeeCompletionSavedAt());
		verify(goalRepository).save(goal);
	}

	@Test
	void fullCompletionRequiresAndStoresEvidenceOrAComment() {
		assertThrows(IllegalArgumentException.class,
				() -> goalService.updateGoalCompletion(1L, 2L, 100.0, null, null));

		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		goalService.updateGoalCompletion(1L, 2L, 100.0, null, "https://evidence.example/report");

		assertEquals("https://evidence.example/report", goal.getCompletionEvidence());
		assertEquals(100.0, goal.getProgressPercentage());
		verify(goalRepository).save(goal);
	}

	@Test
	void completionCannotBeChangedAfterFirstSave() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setProgressPercentage(80.0);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		assertThrows(IllegalStateException.class, () -> goalService.updateGoalCompletion(1L, 2L, 90.0));

		assertEquals(80.0, goal.getProgressPercentage());
		org.mockito.Mockito.verify(goalRepository, org.mockito.Mockito.never()).save(goal);
	}

	@Test
	void completionCannotBeChangedWhileSubmittedOrApproved() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		for (com.pms.system.enums.KpiStatus status : List.of(
				com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED,
				com.pms.system.enums.KpiStatus.COMPLETED)) {
			goal.setStatus(status);
			goal.setEmployeeCompletionSavedAt(null);

			assertThrows(IllegalStateException.class, () -> goalService.updateGoalCompletion(1L, 2L, 90.0));
		}

		org.mockito.Mockito.verify(goalRepository, org.mockito.Mockito.never()).save(goal);
	}

	@Test
	void progressUpdateCannotBypassTheCompletionLock() {
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setProgressPercentage(80.0);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		assertThrows(IllegalStateException.class, () -> goalService.updateProgress(2L, 90.0, "Changed progress."));

		assertEquals(80.0, goal.getProgressPercentage());
		org.mockito.Mockito.verify(goalRepository, org.mockito.Mockito.never()).save(goal);
	}

	@Test
	void completionCanBeEditedAgainAfterReviewerReturnsIt() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setStatus(com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED);
		goal.setProgressPercentage(80.0);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(employeeRepository.findById(3L)).thenReturn(Optional.of(new com.pms.system.pms.entity.Employee()));

		goalService.returnGoalCompletion(2L, "Please correct the evidence.");
		goalService.updateGoalCompletion(1L, 2L, 90.0);

		assertEquals(com.pms.system.enums.KpiStatus.IN_PROGRESS, goal.getStatus());
		assertEquals(90.0, goal.getProgressPercentage());
		org.junit.jupiter.api.Assertions.assertNotNull(goal.getEmployeeCompletionSavedAt());
	}

	@Test
	void corporateScorecardRejectsRatingScaleSelectionInFavorOfManualScores() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));

		assertThrows(IllegalStateException.class, () -> goalService.updateGoalRating(1L, 2L, 10L, "RATER01"));

		org.mockito.Mockito.verify(goalRepository, org.mockito.Mockito.never()).save(any());
	}

	@Test
	void corporateScorecardObjectivePersistsAndDisplaysAssignedKpiOwner() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal goal = goal(GoalReviewStatus.PENDING);
		Employee assignedOwner = new Employee();
		assignedOwner.setId(99L);
		assignedOwner.setEmployeeName("Assigned Director");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(any(Goal.class))).thenAnswer(invocation -> {
			Goal saved = invocation.getArgument(0);
			GoalDTO result = new GoalDTO();
			result.setId(saved.getId());
			result.setAssignedEmployeeId(saved.getAssignedEmployeeId());
			return result;
		});
		when(employeeRepository.existsById(99L)).thenReturn(true);
		when(employeeRepository.findDesignationNameByEmployeeId(99L)).thenReturn(Optional.of("Director"));
		when(employeeRepository.findById(99L)).thenReturn(Optional.of(assignedOwner));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Portfolio growth");
		update.setMeasures("FY delivery");
		update.setTarget("Grow 8%");
		update.setAssignedEmployeeId(99L);

		GoalDTO saved = goalService.saveGoalSheetGoal(1L, update);

		assertEquals(99L, goal.getAssignedEmployeeId());
		assertEquals(99L, saved.getAssignedEmployeeId());
		assertEquals("Assigned Director", saved.getAssignedEmployeeName());
		when(goalRepository.findAllForGoalSheet(1L)).thenReturn(List.of(goal));
		GoalDTO reloaded = goalService.getByGoalSheetId(1L).get(0);
		assertEquals(99L, reloaded.getAssignedEmployeeId());
		assertEquals("Assigned Director", reloaded.getAssignedEmployeeName());
		verify(goalRepository).save(goal);
	}

	@Test
	void corporateScorecardObjectiveCannotBeSavedWithoutAssignedOwner() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		GoalDTO update = new GoalDTO();
		update.setGoalTitle("Portfolio growth");
		update.setMeasures("FY delivery");
		update.setTarget("Grow 8%");

		assertThrows(IllegalArgumentException.class, () -> goalService.saveGoalSheetGoal(1L, update));

		verify(goalRepository, never()).save(any(Goal.class));
	}

	@Test
	void corporateManualScoresProduceWeightedKpiScores() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal first = goal(GoalReviewStatus.ACCEPTED);
		first.setWeightage(40.0);
		first.setManualScore(new BigDecimal("4.50"));
		Goal second = goal(GoalReviewStatus.ACCEPTED);
		second.setId(3L);
		second.setWeightage(60.0);
		second.setManualScore(new BigDecimal("3.00"));
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findAllForGoalSheet(1L)).thenReturn(List.of(first, second));
		when(goalMapper.toDTO(any(Goal.class))).thenAnswer(invocation -> {
			Goal goal = invocation.getArgument(0);
			GoalDTO dto = new GoalDTO();
			dto.setManualScore(goal.getManualScore());
			return dto;
		});

		List<GoalDTO> results = goalService.getByGoalSheetId(1L);

		assertEquals("4.5", results.get(0).getRatingDone());
		assertEquals(1.8, results.get(0).getWeightedScore(), 0.0001);
		assertEquals("3", results.get(1).getRatingDone());
		assertEquals(1.8, results.get(1).getWeightedScore(), 0.0001);
	}

	@Test
	void corporateKpiActualResultAndEvidenceCanBeUpdatedBeforeSubmission() {
		GoalSheet sheet = sheet(ApplicationStatus.IN_PROGRESS);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		goalService.updateCorporateGoalResult(1L, 2L, " 15 percent growth ",
				" https://evidence.example/report ", new BigDecimal("4.25"));

		assertEquals("15 percent growth", goal.getActualValue());
		assertEquals("https://evidence.example/report", goal.getCompletionEvidence());
		assertEquals(new BigDecimal("4.25"), goal.getManualScore());
		verify(goalRepository).save(goal);
		verify(auditLogService).createAuditLog(any());
	}

	@Test
	void corporateKpiActualValueLimitsAreValidatedWhenConfigured() {
		GoalSheet sheet = sheet(ApplicationStatus.IN_PROGRESS);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setActualValueMinimum(new BigDecimal("10"));
		goal.setActualValueMaximum(new BigDecimal("20"));
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		assertThrows(IllegalArgumentException.class,
				() -> goalService.updateCorporateGoalResult(1L, 2L, "20.01", null, null));
		goalService.updateCorporateGoalResult(1L, 2L, "10", null, null);

		assertEquals("10", goal.getActualValue());
		verify(goalRepository).save(goal);
	}

	@Test
	void corporateKpiActualValueLimitConfigurationRequiresAnOrderedNumericRange() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Portfolio growth");
		update.setMeasures("FY delivery");
		update.setTarget("8");
		update.setActualValueMinimum(new BigDecimal("20"));
		update.setActualValueMaximum(new BigDecimal("10"));

		assertThrows(IllegalArgumentException.class, () -> goalService.saveGoalSheetGoal(1L, update));
	}

	private static RatingScale ratingScale() {
		RatingScale scale = new RatingScale();
		scale.setId(10L);
		scale.setRatingValue(4.0);
		scale.setRatingName("Exceeds expectations");
		scale.setActive(true);
		return scale;
	}

	private void useValidPerspective(GoalDTO goal) {
		goal.setBscPerspectiveId(1L);
		goal.setStartDate("2026-01-01T09:00");
		goal.setDeadline("2026-12-31T17:00");
		when(bscPerspectiveRepository.findById(1L)).thenReturn(Optional.of(BscPerspective.builder()
				.id(1L)
				.perspectiveName("Financial")
				.active(true)
				.build()));
	}

	private static GoalSheet sheet(ApplicationStatus status) {
		GoalSheet sheet = new GoalSheet();
		sheet.setId(1L);
		sheet.setEmployeeId(3L);
		sheet.setPerformanceCycleId(100L);
		sheet.setStatus(status);
		return sheet;
	}

	private static PerformanceCycle cycle(PerformanceCycleStatus status) {
		return cycle(AppraisalCycleType.ANNUAL, status);
	}

	private static PerformanceCycle cycle(AppraisalCycleType type, PerformanceCycleStatus status) {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setCycleType(type);
		cycle.setStatus(status);
		return cycle;
	}

	private static PerformanceCycle midYearCycle() {
		PerformanceCycle cycle = cycle(AppraisalCycleType.ANNUAL, PerformanceCycleStatus.IN_PROGRESS);
		cycle.setActive(true);
		cycle.setMidYearStartDate(LocalDate.now().minusDays(1));
		cycle.setMidYearEndDate(LocalDate.now().plusDays(1));
		return cycle;
	}

	private static PerformanceCycle cycleWithOpenPeriods(AppraisalCycleType type) {
		PerformanceCycle cycle = cycle(type, PerformanceCycleStatus.DRAFT);
		LocalDate today = LocalDate.now();
		int count = switch (type) {
			case QUARTERLY, MID_YEAR -> 1;
			case ANNUAL -> 1;
			case MONTHLY -> 0;
		};
		List<PerformanceCycleAppraisalPeriod> periods = new java.util.ArrayList<>();
		for (int index = 0; index < count; index++) {
			PerformanceCycleAppraisalPeriod period = new PerformanceCycleAppraisalPeriod();
			period.setStartDate(today.minusDays(1));
			period.setEndDate(today.plusDays(1));
			periods.add(period);
		}
		cycle.setAppraisalPeriods(periods);
		cycle.setActive(true);
		return cycle;
	}

	private static Goal goal(GoalReviewStatus status) {
		Goal goal = new Goal();
		goal.setId(2L);
		goal.setGoalSheetId(1L);
		goal.setEmployeeReviewStatus(status);
		goal.setProgressPercentage(0.0);
		return goal;
	}
}
