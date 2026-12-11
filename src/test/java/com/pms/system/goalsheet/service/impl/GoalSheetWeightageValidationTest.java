package com.pms.system.goalsheet.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.Employee;
import com.pms.system.goalsheet.GoalSheetApprovalRoutingService;
import com.pms.system.master.service.ExecutiveGoalSheetSetterService;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalRatingSubmissionRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.mapper.GoalSheetMapper;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class GoalSheetWeightageValidationTest {

	@Mock
	private GoalSheetRepository goalSheetRepository;
	@Mock
	private GoalRepository goalRepository;
	@Mock
	private GoalRatingSubmissionRepository goalRatingSubmissionRepository;
	@Mock
	private NotificationService notificationService;
	@Mock
	private AuditLogService auditLogService;
	@Mock
	private UserRepository userRepository;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private PerformanceCycleRepository performanceCycleRepository;
	@Mock
	private GoalSheetMapper goalSheetMapper;
	@Mock
	private GoalSheetApprovalRoutingService approvalRoutingService;
	@Mock
	private ExecutiveGoalSheetSetterService executiveGoalSheetSetterService;

	@InjectMocks
	private GoalSheetServiceImpl service;

	@Test
	void corporateScorecardCanBeCreatedWithoutAnEmployee() {
		GoalSheetDTO dto = new GoalSheetDTO();
		dto.setSheetCode("CS-2026-01");
		dto.setTemplateCode("CorporateScorecard_Assessment");
		GoalSheet entity = new GoalSheet();
		entity.setSheetCode(dto.getSheetCode());
		entity.setTemplateCode(dto.getTemplateCode());
		when(goalSheetMapper.toEntity(dto)).thenReturn(entity);
		when(goalSheetRepository.save(any(GoalSheet.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
		when(goalSheetMapper.toDTO(entity)).thenReturn(dto);

		GoalSheetDTO created = service.createGoalSheet(dto);

		assertNotNull(created);
		assertEquals(null, entity.getEmployeeId());
		verify(goalSheetRepository).save(entity);
	}

	@Test
	void standardGoalSheetStillRequiresAnEmployee() {
		GoalSheetDTO dto = new GoalSheetDTO();
		dto.setSheetCode("STD-2026-01");
		dto.setTemplateCode("STANDARD");
		GoalSheet entity = new GoalSheet();
		entity.setTemplateCode("STANDARD");
		when(goalSheetMapper.toEntity(dto)).thenReturn(entity);

		assertThrows(IllegalArgumentException.class, () -> service.createGoalSheet(dto));
	}

	@Test
	void standardGoalSheetDoesNotRequireDesignationGroupMapping() {
		GoalSheetDTO dto = new GoalSheetDTO();
		dto.setSheetCode("STD-2026-02");
		dto.setTemplateCode("STANDARD");
		dto.setEmployeeId(7L);
		GoalSheet entity = new GoalSheet();
		entity.setTemplateCode("STANDARD");
		Employee employee = new Employee();
		employee.setId(7L);
		employee.setDesignationCode("NEW-DESIGNATION");
		Employee authority = new Employee();
		authority.setId(8L);
		when(goalSheetMapper.toEntity(dto)).thenReturn(entity);
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(employee));
		when(approvalRoutingService.getInitialAuthority(employee)).thenReturn(authority);
		when(goalSheetRepository.save(any(GoalSheet.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalSheetMapper.toDTO(entity)).thenReturn(dto);

		GoalSheetDTO created = service.createGoalSheet(dto);

		assertNotNull(created);
		assertEquals(7L, entity.getEmployeeId());
		assertEquals(8L, entity.getSupervisorId());
		verify(goalSheetRepository).save(entity);
	}

	@Test
	void goalSheetDetailsResolveTheLatestApproverFromAuditHistory() {
		GoalSheet sheet = draftSheet();
		sheet.setApprovedAt(java.time.LocalDateTime.now());
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		GoalSheetDTO dto = new GoalSheetDTO();
		when(goalSheetMapper.toDTO(sheet)).thenReturn(dto);
		AuditLogDTO submitted = new AuditLogDTO();
		submitted.setActionType(AuditActionType.SUBMITTED);
		AuditLogDTO approval = new AuditLogDTO();
		approval.setActionType(AuditActionType.APPROVED);
		approval.setUsername("BOARD_APPROVER");
		when(auditLogService.getByEntityTypeAndEntityId(AuditEntityType.GOAL_SHEET, 1L))
				.thenReturn(List.of(submitted, approval));

		GoalSheetDTO result = service.getGoalSheetById(1L);

		assertEquals("BOARD_APPROVER", result.getApprovedBy());
	}

	@Test
	void submissionRejectsGoalWeightagesThatDoNotTotalOneHundredPercent() {
		GoalSheet sheet = draftSheet();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(goal(60.0), goal(39.0)));

		assertThrows(IllegalStateException.class, () -> service.submitGoalSheet(1L));
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void submissionRejectsTotalsThatAreCloseButNotExactlyOneHundredPercent() {
		GoalSheet sheet = draftSheet();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(goal(60.0), goal(39.999)));

		assertThrows(IllegalStateException.class, () -> service.submitGoalSheet(1L));
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void submissionRejectsMissingGoalWeightages() {
		GoalSheet sheet = draftSheet();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(goal(100.0), goal(null)));

		assertThrows(IllegalStateException.class, () -> service.submitGoalSheet(1L));
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void submissionStoresTheValidatedOneHundredPercentTotal() {
		GoalSheet sheet = draftSheet();
		stubGoalSheetSubmissionRouting(sheet, 7L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(goal(60.0), goal(40.0)));

		service.submitGoalSheet(1L);

		assertEquals(100.0, sheet.getTotalWeightage());
		assertEquals(ApplicationStatus.SUBMITTED, sheet.getStatus());
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void submissionCalculatesWeightageFromActiveGoalsOnly() {
		GoalSheet sheet = draftSheet();
		stubGoalSheetSubmissionRouting(sheet, 7L);
		Goal inactiveGoal = goal(null);
		inactiveGoal.setActive(false);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(goal(100.0), inactiveGoal));

		service.submitGoalSheet(1L);

		assertEquals(100.0, sheet.getTotalWeightage());
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void submissionNotifiesTheAssignedSetterForReview() {
		GoalSheet sheet = draftSheet();
		sheet.setSupervisorId(7L);
		sheet.setSheetTitle("Annual goals");
		stubGoalSheetSubmissionRouting(sheet, 7L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(goal(100.0)));

		service.submitGoalSheet(1L);

		ArgumentCaptor<NotificationDTO> notificationCaptor = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(notificationService).createNotification(notificationCaptor.capture());
		assertEquals(7L, notificationCaptor.getValue().getEmployeeId());
		assertEquals("Goal sheet approval required", notificationCaptor.getValue().getSubject());
	}

	@Test
	void submitsCorporateScorecardWithoutSchedulePerspectiveOrMeasurementUnit() {
		GoalSheet sheet = draftSheet();
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		Goal goal = corporateGoal(100.0, null, "Grow revenue", null);
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(goal));

		service.submitGoalSheet(1L);

		assertEquals(ApplicationStatus.SUBMITTED, sheet.getStatus());
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void corporateScorecardSubmissionRequiresEachKpiTarget() {
		GoalSheet sheet = draftSheet();
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(corporateGoal(100.0, 10L, " ", "Percent")));

		assertThrows(IllegalStateException.class, () -> service.submitGoalSheet(1L));
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void submitsCorporateScorecardWithObjectivesAndTargets() {
		GoalSheet sheet = draftSheet();
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(corporateGoal(100.0, null, "Grow revenue", null)));

		service.submitGoalSheet(1L);

		assertEquals(ApplicationStatus.SUBMITTED, sheet.getStatus());
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void corporateResultsCannotBeSubmittedUntilEveryActiveKpiHasAnActualAndRating() {
		GoalSheet sheet = acceptedCorporateSheet();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(corporateGoal(100.0, 10L, "Grow revenue", "Percent")));

		assertThrows(IllegalStateException.class, () -> service.submitCorporateScorecardResults(1L));
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void corporateResultsRequireAManualScoreForEveryActiveKpi() {
		GoalSheet sheet = acceptedCorporateSheet();
		Goal incomplete = corporateGoal(100.0, 10L, "Grow revenue", "Percent");
		incomplete.setActualValue("15 percent growth");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(incomplete));

		assertThrows(IllegalStateException.class, () -> service.submitCorporateScorecardResults(1L));
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void submittingCorporateResultsLocksThemForBoardReview() {
		GoalSheet sheet = acceptedCorporateSheet();
		Goal result = completedCorporateGoal();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(result));

		service.submitCorporateScorecardResults(1L);

		assertNotNull(sheet.getCorporateResultsSubmittedAt());
		verify(goalSheetRepository).save(sheet);
		assertThrows(IllegalStateException.class, () -> service.submitCorporateScorecardResults(1L));
	}

	@Test
	void boardCanApproveOnlySubmittedCorporateResultsAndApprovalIsRecorded() {
		GoalSheet sheet = acceptedCorporateSheet();
		Goal result = completedCorporateGoal();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(result));

		assertThrows(IllegalStateException.class,
				() -> service.approveCorporateScorecardResults(1L, "Reviewed"));

		service.submitCorporateScorecardResults(1L);
		service.approveCorporateScorecardResults(1L, "Reviewed");

		assertNotNull(sheet.getCorporateResultsApprovedAt());
		assertEquals("SYSTEM", sheet.getApprovedBy());
		assertEquals(new java.math.BigDecimal("3.00"), sheet.getCorporateResultsScore());
		assertEquals("Reviewed", sheet.getCorporateResultsApprovalComments());
		assertEquals(ApplicationStatus.APPROVED, sheet.getStatus());
		verify(goalSheetRepository, org.mockito.Mockito.times(2)).save(sheet);
	}

	@Test
	void boardReopeningAnApprovedCorporateScorecardResetsResultsAndInvalidatesApproval() {
		GoalSheet sheet = acceptedCorporateSheet();
		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		sheet.setApprovedAt(java.time.LocalDateTime.now().minusDays(1));
		sheet.setSubmittedAt(java.time.LocalDateTime.now().minusDays(2));
		sheet.setCorporateResultsSubmittedAt(java.time.LocalDateTime.now().minusHours(2));
		sheet.setCorporateResultsApprovedAt(java.time.LocalDateTime.now().minusHours(1));
		sheet.setCorporateResultsApprovedBy("board-user");
		sheet.setCorporateResultsScore(new java.math.BigDecimal("3.00"));
		sheet.setCorporateResultsApprovalComments("Approved");
		Goal result = completedCorporateGoal();
		result.setCompletionEvidence("Evidence");
		result.setRatingScaleId(5L);
		result.setEmployeeReviewStatus(com.pms.system.enums.GoalReviewStatus.ACCEPTED);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(result));

		service.reopenCorporateScorecard(1L, "Correct KPI targets");

		assertEquals(ApplicationStatus.REVISION_REQUESTED, sheet.getStatus());
		assertEquals(null, sheet.getApprovedAt());
		assertEquals(null, sheet.getSubmittedAt());
		assertNotNull(sheet.getRevisionRequestedAt());
		assertEquals(null, sheet.getCorporateResultsSubmittedAt());
		assertEquals(null, sheet.getCorporateResultsApprovedAt());
		assertEquals(null, sheet.getCorporateResultsApprovedBy());
		assertEquals(null, sheet.getCorporateResultsScore());
		assertEquals(null, sheet.getCorporateResultsApprovalComments());
		assertEquals(null, result.getActualValue());
		assertEquals(null, result.getCompletionEvidence());
		assertEquals(null, result.getManualScore());
		assertEquals(null, result.getRatingScaleId());
		assertEquals(com.pms.system.enums.KpiStatus.DRAFT, result.getStatus());
		assertEquals(com.pms.system.enums.GoalReviewStatus.PENDING, result.getEmployeeReviewStatus());
		verify(goalRepository).saveAll(List.of(result));
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void corporateScorecardReopeningRequiresAReasonAndAnApprovedSheet() {
		GoalSheet sheet = acceptedCorporateSheet();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));

		assertThrows(IllegalArgumentException.class, () -> service.reopenCorporateScorecard(1L, " "));
		assertThrows(IllegalStateException.class, () -> service.reopenCorporateScorecard(1L, "Needs correction"));
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void boardApprovalOpensCorporateScorecardForResultsTrackingWithoutEmployeeAcceptance() {
		GoalSheet sheet = draftSheet();
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		sheet.setStatus(ApplicationStatus.SUBMITTED);
		Goal goal = corporateGoal(100.0, 10L, "Grow revenue", "Percent");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(goal));

		service.approveGoalSheet(1L, "Approved by Board");

		assertEquals(ApplicationStatus.ACCEPTED, sheet.getStatus());
		assertNotNull(sheet.getApprovedAt());
		assertEquals("SYSTEM", sheet.getApprovedBy());
		assertEquals(com.pms.system.enums.KpiStatus.IN_PROGRESS, goal.getStatus());
		verify(goalRepository).saveAll(List.of(goal));
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void finalReportingAuthorityCanCompleteAppraisalAfterSubmittingItsRatings() {
		GoalSheet sheet = draftSheet();
		sheet.setEmployeeId(20L);
		sheet.setTemplateCode("STANDARD");
		sheet.setSupervisorId(21L);
		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		Goal first = goal(60.0);
		first.setId(2L);
		first.setRatingScaleId(4L);
		Goal second = goal(40.0);
		second.setId(3L);
		second.setRatingScaleId(5L);
		Employee subject = new Employee();
		subject.setId(20L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(first, second));
		when(goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(2L, "CEO01")).thenReturn(true);
		when(goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(3L, "CEO01")).thenReturn(true);
		when(approvalRoutingService.getNextAuthority(subject, 21L)).thenReturn(null);

		service.approveAppraisalStep(1L, "Approved", "CEO01");

		assertEquals(ApplicationStatus.COMPLETED, sheet.getStatus());
		assertEquals("CEO01", sheet.getApprovedBy());
		verify(goalSheetRepository).save(sheet);
		verify(auditLogService).createAuditLog(any());
	}

	@Test
	void appraisalStepCannotBeApprovedUntilCurrentAuthorityRatesEveryGoal() {
		GoalSheet sheet = draftSheet();
		sheet.setEmployeeId(20L);
		sheet.setTemplateCode("STANDARD");
		sheet.setSupervisorId(21L);
		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		Goal ratedGoal = goal(60.0);
		ratedGoal.setId(2L);
		ratedGoal.setRatingScaleId(4L);
		Goal unratedGoal = goal(40.0);
		unratedGoal.setId(3L);
		Employee subject = new Employee();
		subject.setId(20L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(ratedGoal, unratedGoal));
		when(goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(2L, "MANAGER01")).thenReturn(true);
		when(goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(3L, "MANAGER01")).thenReturn(false);

		assertThrows(IllegalStateException.class,
				() -> service.approveAppraisalStep(1L, null, "MANAGER01"));

		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void acceptanceRejectsWeightagesThatDoNotTotalOneHundredPercent() {
		GoalSheet sheet = draftSheet();
		sheet.setStatus(ApplicationStatus.APPROVED);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(goal(60.0), goal(39.0)));

		assertThrows(IllegalStateException.class, () -> service.acceptGoalSheet(1L));
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	private GoalSheet draftSheet() {
		GoalSheet sheet = new GoalSheet();
		sheet.setId(1L);
		sheet.setSheetTitle("Annual goals");
		sheet.setStatus(ApplicationStatus.DRAFT);
		return sheet;
	}

	private void stubGoalSheetSubmissionRouting(GoalSheet sheet, Long authorityId) {
		Employee subject = new Employee();
		subject.setId(1L);
		sheet.setEmployeeId(subject.getId());
		Employee authority = new Employee();
		authority.setId(authorityId);
		when(employeeRepository.findById(subject.getId())).thenReturn(Optional.of(subject));
		when(approvalRoutingService.getInitialAuthority(subject)).thenReturn(authority);
		when(employeeRepository.findById(authorityId)).thenReturn(Optional.of(authority));
	}

	private Goal goal(Double weightage) {
		Goal goal = new Goal();
		goal.setWeightage(weightage);
		return goal;
	}

	private Goal corporateGoal(Double weightage, Long strategicObjectiveId, String target, String unit) {
		Goal goal = goal(weightage);
		goal.setStrategicObjectiveId(strategicObjectiveId);
		goal.setTarget(target);
		goal.setUnit(unit);
		return goal;
	}

	private GoalSheet acceptedCorporateSheet() {
		GoalSheet sheet = draftSheet();
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		sheet.setStatus(ApplicationStatus.ACCEPTED);
		return sheet;
	}

	private Goal completedCorporateGoal() {
		Goal goal = corporateGoal(100.0, 10L, "Grow revenue", "Percent");
		goal.setActualValue("15 percent growth");
		goal.setManualScore(new java.math.BigDecimal("3.00"));
		return goal;
	}
}
