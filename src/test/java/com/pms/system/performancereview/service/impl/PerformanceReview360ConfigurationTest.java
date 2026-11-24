package com.pms.system.performancereview.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.ReviewStatus;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.master.repository.DesignationGroupingRepository;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeGroup;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.mapper.PerformanceReviewMapper;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.RatingConvergenceHistoryRepository;
import com.pms.system.performancereview.service.Appraisal360ScoringService;
import com.pms.system.performancereview.service.PerformanceReviewSupervisorResolver;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PerformanceReview360ConfigurationTest {

	@Mock
	private PerformanceReviewRepository performanceReviewRepository;
	@Mock
	private RatingConvergenceHistoryRepository ratingConvergenceHistoryRepository;
	@Mock
	private PerformancePlanRepository performancePlanRepository;
	@Mock
	private PerformanceReviewMapper performanceReviewMapper;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private NotificationService notificationService;
	@Mock
	private AuditLogService auditLogService;
	@Mock
	private UserRepository userRepository;
	@Mock
	private DesignationGroupingRepository designationGroupingRepository;
	@Mock
	private PerformanceCycleRepository performanceCycleRepository;
	@Mock
	private Appraisal360ScoringService appraisal360ScoringService;
	@Mock
	private PerformanceReviewSupervisorResolver supervisorResolver;

	@InjectMocks
	private PerformanceReviewServiceImpl service;

	@BeforeEach
	void defaultToTheCurrentSupervisorWhenNoTransferApplies() {
		lenient().when(supervisorResolver.resolveTransferSupervisor(any(), any())).thenReturn(null);
	}

	@Test
	void supervisorAssessmentDoesNotWaitForIndependent360Feedback() {
		PerformanceReview review = new PerformanceReview();
		review.setId(1L);
		review.setPerformancePlanId(10L);
		review.setStatus(ReviewStatus.SELF_ASSESSMENT_COMPLETED);
		PerformancePlan plan = new PerformancePlan();
		plan.setEmployeeId(5L);
		Employee employee = new Employee();
		employee.setId(5L);
		employee.setEmployeeGroup(EmployeeGroup.builder().groupCode("GROUP_A").groupName("Group A").build());
		Employee supervisor = new Employee();
		supervisor.setId(7L);
		employee.setManager(supervisor);

		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(plan));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
		when(performanceReviewRepository.save(any(PerformanceReview.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		service.submitSupervisorAssessment(1L, 7L, 3.0, null, "Reviewed", "supervisor");

		assertEquals(ReviewStatus.MANAGER_ASSESSMENT_COMPLETED, review.getStatus());
		verify(performanceReviewRepository).save(review);
		verify(appraisal360ScoringService, never()).includeApproved360Score(any(), anyInt(), any(), any());
	}

	@Test
	void transferredEmployeeReviewIsAssignedToThePreviousSupervisorWhenRequired() {
		PerformanceReview review = new PerformanceReview();
		review.setId(3L);
		review.setPerformancePlanId(30L);
		review.setStatus(ReviewStatus.SELF_ASSESSMENT_COMPLETED);
		PerformancePlan plan = new PerformancePlan();
		plan.setEmployeeId(9L);
		Employee employee = new Employee();
		employee.setId(9L);
		Employee currentSupervisor = new Employee();
		currentSupervisor.setId(7L);
		employee.setManager(currentSupervisor);
		when(performanceReviewRepository.findById(3L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(30L)).thenReturn(Optional.of(plan));
		when(employeeRepository.findById(9L)).thenReturn(Optional.of(employee));
		when(supervisorResolver.resolveTransferSupervisor(review, employee)).thenReturn(8L);
		when(performanceReviewRepository.save(any(PerformanceReview.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		assertThrows(IllegalStateException.class,
				() -> service.submitSupervisorAssessment(3L, 7L, 3.0, null, "Current supervisor", "current"));
		service.submitSupervisorAssessment(3L, 8L, 3.0, null, "Previous supervisor", "previous");

		assertEquals(ReviewStatus.MANAGER_ASSESSMENT_COMPLETED, review.getStatus());
		verify(performanceReviewRepository).save(review);
	}

	@Test
	void designatedBranchManagerUsesApprovedWeighted360ScoreRegardlessOfEmployeeGroup() {
		PerformanceReview review = new PerformanceReview();
		review.setId(2L);
		review.setPerformancePlanId(20L);
		review.setStatus(ReviewStatus.SELF_ASSESSMENT_COMPLETED);
		PerformancePlan plan = new PerformancePlan();
		plan.setEmployeeId(6L);
		plan.setPerformanceCycleId(2026L);
		Employee employee = new Employee();
		employee.setId(6L);
		employee.setPositionJobTitle("Branch Manager");
		Employee supervisor = new Employee();
		supervisor.setId(8L);
		employee.setManager(supervisor);
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceReviewRepository.findById(2L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(20L)).thenReturn(Optional.of(plan));
		when(employeeRepository.findById(6L)).thenReturn(Optional.of(employee));
		when(performanceCycleRepository.findById(2026L)).thenReturn(Optional.of(cycle));
		when(appraisal360ScoringService.includeApproved360Score(6L, 2026, "branch-manager",
				new java.math.BigDecimal("3.0")))
				.thenReturn(new Appraisal360ScoringService.ScoringResult(new java.math.BigDecimal("3.20"),
						new java.math.BigDecimal("4.00"), new java.math.BigDecimal("1.00"),
						new java.math.BigDecimal("20")));
		when(performanceReviewRepository.save(any(PerformanceReview.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		service.submitSupervisorAssessment(2L, 8L, 3.0, null, "Reviewed", "supervisor");

		assertEquals(new java.math.BigDecimal("3.0"), review.getManagerRating());
		assertEquals(new java.math.BigDecimal("3.20"), review.getConvergedRating());
		assertEquals(new java.math.BigDecimal("4.00"), review.getFeedback360Score());
		assertEquals(new java.math.BigDecimal("20"), review.getFeedback360WeightPercent());
	}
}
