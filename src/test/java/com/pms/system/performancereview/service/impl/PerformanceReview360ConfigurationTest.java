package com.pms.system.performancereview.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.ReviewStatus;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.mapper.PerformanceReviewMapper;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PerformanceReview360ConfigurationTest {

	@Mock
	private PerformanceReviewRepository performanceReviewRepository;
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

	@InjectMocks
	private PerformanceReviewServiceImpl service;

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
		Employee supervisor = new Employee();
		supervisor.setId(7L);
		employee.setManager(supervisor);

		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(plan));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));

		service.submitSupervisorAssessment(1L, 7L, 3.0, null, "Reviewed", "supervisor");

		assertEquals(ReviewStatus.MANAGER_ASSESSMENT_COMPLETED, review.getStatus());
		verify(performanceReviewRepository).save(review);
	}
}
