package com.pms.system.goalsheet.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.KpiStatus;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.goalsheet.GoalSheetApprovalRoutingService;
import com.pms.system.master.service.ExecutiveGoalSheetSetterService;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.repository.GoalRatingSubmissionRepository;
import com.pms.system.pms.mapper.GoalSheetMapper;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class GoalSheetServiceApprovalRoutingTest {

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

	private GoalSheetServiceImpl service;

	@BeforeEach
	void setUp() {
		service = new GoalSheetServiceImpl(goalSheetRepository, goalRepository, goalRatingSubmissionRepository,
				notificationService, auditLogService, userRepository, employeeRepository, performanceCycleRepository,
				goalSheetMapper, approvalRoutingService, executiveGoalSheetSetterService);
		org.mockito.Mockito.lenient().when(goalSheetRepository.save(any(GoalSheet.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Test
	void standardApprovalAdvancesToNextAuthorityWithoutFinalizingEarly() {
		Employee employee = employee(1L, "Officer");
		Employee nextAuthority = employee(3L, "Chief");
		GoalSheet sheet = submittedSheet(1L, 1L, 2L, "STANDARD");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(3L)).thenReturn(Optional.of(nextAuthority));
		when(approvalRoutingService.getNextAuthority(employee, 2L)).thenReturn(nextAuthority);

		service.approveGoalSheet(1L, "Reviewed");

		assertEquals(ApplicationStatus.SUBMITTED, sheet.getStatus());
		assertEquals(3L, sheet.getSupervisorId());
		assertNull(sheet.getApprovedAt());
		assertNull(sheet.getApprovedBy());
		verify(notificationService).createNotification(any());
	}

	@Test
	void standardApprovalCompletesOnlyWhenTheCurrentAuthorityIsTheFinalOne() {
		Employee employee = employee(1L, "Officer");
		GoalSheet sheet = submittedSheet(3L, 1L, 5L, "STANDARD");
		when(goalSheetRepository.findById(3L)).thenReturn(Optional.of(sheet));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee));
		when(approvalRoutingService.getNextAuthority(employee, 5L)).thenReturn(null);

		service.approveGoalSheet(3L, "Final review");

		assertEquals(ApplicationStatus.APPROVED, sheet.getStatus());
		assertNotNull(sheet.getApprovedAt());
		assertEquals("SYSTEM", sheet.getApprovedBy());
	}

	@Test
	void corporateScorecardApprovalRetainsItsExistingBoardCompletionBehavior() {
		GoalSheet sheet = submittedSheet(2L, null, null, "CorporateScorecard_Assessment");
		Goal goal = new Goal();
		goal.setActive(true);
		goal.setStatus(KpiStatus.DRAFT);
		when(goalSheetRepository.findById(2L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(2L)).thenReturn(List.of(goal));

		service.approveGoalSheet(2L, "Board approved");

		assertEquals(ApplicationStatus.ACCEPTED, sheet.getStatus());
		assertEquals(KpiStatus.IN_PROGRESS, goal.getStatus());
		verify(approvalRoutingService, never()).getNextAuthority(any(), any());
	}

	@Test
	void appraisalApprovalAdvancesToTheNextAuthorityOnlyAfterCurrentAuthorityRatesEveryGoal() {
		Employee subject = employee(1L, "Officer");
		Employee nextAuthority = employee(3L, "Chief");
		GoalSheet sheet = appraisalSheet(4L, 1L, 2L);
		Goal goal = ratedGoal(10L);
		when(goalSheetRepository.findById(4L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(4L)).thenReturn(List.of(goal));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(subject));
		when(approvalRoutingService.getNextAuthority(subject, 2L)).thenReturn(nextAuthority);
		when(employeeRepository.findById(3L)).thenReturn(Optional.of(nextAuthority));
		when(goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(10L, "MANAGER01")).thenReturn(true);

		service.approveAppraisalStep(4L, "Reviewed", "manager01");

		assertEquals(ApplicationStatus.IN_PROGRESS, sheet.getStatus());
		assertEquals(3L, sheet.getSupervisorId());
		assertNull(sheet.getApprovedAt());
		verify(notificationService).createNotification(any());
	}

	@Test
	void configuredExecutiveGoalSheetIsSentToTheExecutiveAndAppraisalUsesItsReportingChain() {
		Employee ceo = employee(1L, "Chief Executive Officer");
		Employee reportingAuthority = employee(2L, "Board of Directors");
		Employee nextAuthority = employee(3L, "Chair");
		GoalSheet sheet = submittedSheet(8L, 1L, 2L, "STANDARD");
		sheet.setStatus(ApplicationStatus.DRAFT);
		sheet.setExecutiveSetterManaged(true);
		Goal goal = new Goal();
		goal.setWeightage(100.0);
		goal.setActive(true);
		when(goalSheetRepository.findById(8L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(8L)).thenReturn(List.of(goal));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(ceo));
		when(approvalRoutingService.getInitialAuthority(ceo, true)).thenReturn(reportingAuthority);

		service.submitGoalSheet(8L);

		assertEquals(ApplicationStatus.SUBMITTED, sheet.getStatus());
		assertEquals(2L, sheet.getSupervisorId());
		verify(notificationService).createNotification(argThat(notification ->
				notification.getEmployeeId().equals(ceo.getId())));
		verify(approvalRoutingService, never()).getInitialAuthority(ceo);

		GoalSheet appraisal = appraisalSheet(9L, 1L, 2L);
		appraisal.setExecutiveSetterManaged(true);
		Goal ratedGoal = ratedGoal(14L);
		when(goalSheetRepository.findById(9L)).thenReturn(Optional.of(appraisal));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(9L)).thenReturn(List.of(ratedGoal));
		when(approvalRoutingService.getNextAuthority(ceo, 2L, true)).thenReturn(nextAuthority);
		when(employeeRepository.findById(3L)).thenReturn(Optional.of(nextAuthority));
		when(goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(14L, "MANAGER01")).thenReturn(true);

		service.approveAppraisalStep(9L, "Reviewed", "manager01");

		assertEquals(3L, appraisal.getSupervisorId());
		assertEquals(ApplicationStatus.IN_PROGRESS, appraisal.getStatus());
	}

	@Test
	void appraisalApprovalCannotForwardUntilCurrentAuthorityRatesEveryGoal() {
		GoalSheet sheet = appraisalSheet(5L, 1L, 2L);
		Goal goal = ratedGoal(11L);
		when(goalSheetRepository.findById(5L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(5L)).thenReturn(List.of(goal));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee(1L, "Officer")));

		org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
				() -> service.approveAppraisalStep(5L, null, "manager01"));

		verify(approvalRoutingService, never()).getNextAuthority(any(), any());
		verify(goalSheetRepository, never()).save(sheet);
	}

	@Test
	void finalReportingAuthorityCompletesAppraisalAndCeoSheetRemainsBoardApproved() {
		Employee subject = employee(1L, "Officer");
		GoalSheet sheet = appraisalSheet(6L, 1L, 5L);
		Goal goal = ratedGoal(12L);
		when(goalSheetRepository.findById(6L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(6L)).thenReturn(List.of(goal));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(subject));
		when(approvalRoutingService.getNextAuthority(subject, 5L)).thenReturn(null);
		when(goalRatingSubmissionRepository.existsByGoalIdAndRaterUsername(12L, "CEO01")).thenReturn(true);

		service.approveAppraisalStep(6L, "Final review", "CEO01");

		assertEquals(ApplicationStatus.COMPLETED, sheet.getStatus());
		assertEquals("CEO01", sheet.getApprovedBy());
		assertNotNull(sheet.getApprovedAt());

		Employee ceo = employee(20L, "Chief Executive Officer");
		GoalSheet ceoSheet = appraisalSheet(7L, 20L, null);
		Goal ceoGoal = ratedGoal(13L);
		ceoGoal.setAssignedEmployeeId(30L);
		when(goalSheetRepository.findById(7L)).thenReturn(Optional.of(ceoSheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(7L)).thenReturn(List.of(ceoGoal));
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(ceo));

		service.approveAppraisalStep(7L, "Board approval", "BOARD01");

		assertEquals(ApplicationStatus.COMPLETED, ceoSheet.getStatus());
		assertEquals("BOARD01", ceoSheet.getApprovedBy());
		verify(approvalRoutingService, never()).getNextAuthority(ceo, null);
	}

	private GoalSheet submittedSheet(Long id, Long employeeId, Long supervisorId, String templateCode) {
		GoalSheet sheet = new GoalSheet();
		sheet.setId(id);
		sheet.setEmployeeId(employeeId);
		sheet.setSupervisorId(supervisorId);
		sheet.setTemplateCode(templateCode);
		sheet.setStatus(ApplicationStatus.SUBMITTED);
		sheet.setSheetTitle("Test Sheet");
		return sheet;
	}

	private GoalSheet appraisalSheet(Long id, Long employeeId, Long supervisorId) {
		GoalSheet sheet = submittedSheet(id, employeeId, supervisorId, "STANDARD");
		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		sheet.setSheetTitle("Appraisal sheet");
		return sheet;
	}

	private Goal ratedGoal(Long id) {
		Goal goal = new Goal();
		goal.setId(id);
		goal.setRatingScaleId(5L);
		return goal;
	}

	private Employee employee(Long id, String title) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeName(title);
		employee.setPositionJobTitle(title);
		return employee;
	}
}
