package com.pms.system.goal.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;
import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.GoalReviewStatus;
import com.pms.system.goal.service.impl.GoalServiceImpl;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.mapper.GoalMapper;
import com.pms.system.pms.repository.BscPerspectiveRepository;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.OkrRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;
import com.pms.system.pms.repository.TaskRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class GoalServiceObjectiveReviewTest {

	@Mock
	private GoalRepository goalRepository;
	@Mock
	private GoalSheetRepository goalSheetRepository;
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

	@Test
	void acceptingLastObjectiveAcceptsSheetAndLocksObjective() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(goal));

		goalService.acceptGoalObjective(1L, 2L);

		assertEquals(GoalReviewStatus.ACCEPTED, goal.getEmployeeReviewStatus());
		assertEquals(ApplicationStatus.ACCEPTED, sheet.getStatus());
		verify(goalSheetRepository).save(sheet);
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
	void savingReturnedObjectiveResetsItForEmployeeReview() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.REVISION_REQUESTED);
		goal.setEmployeeReviewComments("Old feedback");
		goal.setEmployeeReviewedAt(LocalDateTime.now());
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Updated objective");
		update.setMeasures("Revised measure");
		update.setTarget("Revised target");
		goalService.saveGoalSheetGoal(1L, update);

		assertEquals(GoalReviewStatus.PENDING, goal.getEmployeeReviewStatus());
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
	void appraiserCannotRateIndividualGoalBeforeSheetSubmission() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		goal.setSelfRatingScaleId(10L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));

		assertThrows(IllegalStateException.class, () -> goalService.updateGoalRating(1L, 2L, 11L));

		org.mockito.Mockito.verify(goalRepository, org.mockito.Mockito.never()).save(goal);
	}

	@Test
	void appraiserCanRateIndividualGoalAfterSheetSubmission() {
		GoalSheet sheet = sheet(ApplicationStatus.IN_PROGRESS);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		goal.setSelfRatingScaleId(10L);
		RatingScale scale = ratingScale();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(ratingScaleRepository.findById(10L)).thenReturn(Optional.of(scale));

		goalService.updateGoalRating(1L, 2L, 10L);

		assertEquals(10L, goal.getRatingScaleId());
		verify(goalRepository).save(goal);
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
	void submittingCompletedSheetForAppraisalMovesItToProgressAndNotifiesCreator() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setCreatedBy("SETTER001");
		sheet.setSheetTitle("Annual goals");
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		goal.setSelfRatingScaleId(10L);
		Employee creator = new Employee();
		creator.setId(7L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(goal));
		when(employeeRepository.findDesignationNameByEmployeeId(3L)).thenReturn(Optional.of("Analyst"));
		when(employeeRepository.findByEmployeeCodeIgnoreCase("SETTER001")).thenReturn(Optional.of(creator));
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(creator));
		when(employeeRepository.existsById(7L)).thenReturn(true);

		goalService.submitGoalSheetForAppraisal(1L);

		assertEquals(ApplicationStatus.IN_PROGRESS, sheet.getStatus());
		verify(goalSheetRepository).save(sheet);
		ArgumentCaptor<NotificationDTO> notificationCaptor = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(notificationService).createNotification(notificationCaptor.capture());
		assertEquals(7L, notificationCaptor.getValue().getEmployeeId());
		assertEquals("Goal sheet ready for appraisal", notificationCaptor.getValue().getSubject());
	}

	@Test
	void savingCorporateAssessmentPersistsManualActualScoreAndRationale() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Portfolio growth");
		update.setMeasures("FY delivery");
		update.setTarget("Grow 8%");
		update.setActualValue("7.5%");
		update.setManualScore(new BigDecimal("4.25"));
		update.setRationale("Exceeded target.");
		goalService.saveGoalSheetGoal(1L, update);

		assertEquals("7.5%", goal.getActualValue());
		assertEquals(new BigDecimal("4.25"), goal.getManualScore());
		assertEquals("Exceeded target.", goal.getRationale());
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
		update.setGoalTitle("Improve service delivery");
		update.setMeasures("Resolve cases\nImprove satisfaction");
		update.setTarget("90% resolved on time");
		update.setWeightageBreakdown("30%\n70%");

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
	void corporateScorecardAppraiserCanRateWithoutEmployeeSelfAssessment() {
		GoalSheet sheet = sheet(ApplicationStatus.ACCEPTED);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		RatingScale scale = ratingScale();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(ratingScaleRepository.findById(10L)).thenReturn(Optional.of(scale));

		goalService.updateGoalRating(1L, 2L, 10L);

		assertEquals(10L, goal.getRatingScaleId());
		verify(goalRepository).save(goal);
	}

	@Test
	void corporateScorecardObjectiveRequiresAssignedAppraiser() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Portfolio growth");
		update.setMeasures("FY delivery");
		update.setTarget("Grow 8%");

		assertThrows(IllegalArgumentException.class, () -> goalService.saveGoalSheetGoal(1L, update));
	}

	@Test
	void corporateScorecardRejectsAppraiserOutsideAllowedDesignationGroups() {
		GoalSheet sheet = sheet(ApplicationStatus.DRAFT);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(employeeRepository.findDesignationNameByEmployeeId(3L)).thenReturn(Optional.of("CEO"));
		when(employeeRepository.findDesignationNameByEmployeeId(99L)).thenReturn(Optional.of("Branch Manager"));
		when(employeeRepository.existsById(99L)).thenReturn(true);

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Portfolio growth");
		update.setMeasures("FY delivery");
		update.setTarget("Grow 8%");
		update.setAssignedEmployeeId(99L);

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

	private static GoalSheet sheet(ApplicationStatus status) {
		GoalSheet sheet = new GoalSheet();
		sheet.setId(1L);
		sheet.setEmployeeId(3L);
		sheet.setStatus(status);
		return sheet;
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
