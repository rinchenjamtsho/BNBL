package com.pms.system.notification.job;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.notification.service.NotificationReminderSettings;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.NotificationRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.SystemConfigRepository;
import com.pms.system.performancereview.service.PerformanceReviewSupervisorResolver;

@ExtendWith(MockitoExtension.class)
class AppraisalDeadlineReminderJobTest {

	private static final Long EMPLOYEE_ID = 101L;
	private static final Long SUPERVISOR_ID = 202L;
	private static final Long PLAN_ID = 303L;
	private static final Long CYCLE_ID = 404L;
	private static final Long REVIEW_ID = 505L;
	private static final LocalDate DUE_DATE = LocalDate.of(2026, 12, 31);

	@Mock
	private PerformanceCycleRepository performanceCycleRepository;
	@Mock
	private PerformancePlanRepository performancePlanRepository;
	@Mock
	private PerformanceReviewRepository performanceReviewRepository;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private NotificationRepository notificationRepository;
	@Mock
	private NotificationService notificationService;
	@Mock
	private SystemConfigRepository systemConfigRepository;
	@Mock
	private NotificationReminderSettings reminderSettings;
	@Mock
	private PerformanceReviewSupervisorResolver supervisorResolver;

	@InjectMocks
	private AppraisalDeadlineReminderJob job;

	private PerformanceReview review;
	private Employee employee;

	@BeforeEach
	void setUp() {
		lenient().when(supervisorResolver.resolveTransferSupervisor(any(), any())).thenReturn(null);
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(CYCLE_ID);
		cycle.setCycleName("2026 Annual Appraisal");
		cycle.setActive(true);
		cycle.setAppraisalEndDate(DUE_DATE);
		when(performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc())
				.thenReturn(List.of(cycle));

		PerformancePlan plan = new PerformancePlan();
		plan.setId(PLAN_ID);
		plan.setEmployeeId(EMPLOYEE_ID);
		plan.setPerformanceCycleId(CYCLE_ID);
		when(performancePlanRepository.findByPerformanceCycleIdOrderByCreatedAtDesc(CYCLE_ID))
				.thenReturn(List.of(plan));

		review = new PerformanceReview();
		review.setId(REVIEW_ID);
		review.setPerformancePlanId(PLAN_ID);
		review.setStatus(ReviewStatus.SUPERVISOR_REVIEW_PENDING);
		review.setFinalSupervisorId(SUPERVISOR_ID);
		when(performanceReviewRepository.findByPerformancePlanIdIn(List.of(PLAN_ID)))
				.thenReturn(List.of(review));

		employee = new Employee();
		employee.setId(EMPLOYEE_ID);
		employee.setEmployeeName("Test Employee");
		employee.setManagerId(SUPERVISOR_ID);
		when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee));
	}

	@Test
	void sendsApproachingDeadlineToAssignedSupervisorWithEmployeeAndDueDate() {
		when(notificationRepository.existsByNotificationCode(anyString())).thenReturn(false);
		job.sendAppraisalDeadlineReminders(DUE_DATE.minusDays(2), 3);

		ArgumentCaptor<NotificationDTO> notification = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(notificationService).createNotification(notification.capture());
		assertEquals(SUPERVISOR_ID, notification.getValue().getEmployeeId());
		assertEquals("APPRAISAL_DEADLINE", notification.getValue().getNotificationType());
		assertTrue(notification.getValue().getMessage().contains("complete the supervisor assessment"));
		assertTrue(notification.getValue().getMessage().contains("Test Employee"));
		assertTrue(notification.getValue().getMessage().contains(DUE_DATE.toString()));
		assertEquals("/performance-reviews/all", notification.getValue().getLink());
	}

	@Test
	void sendsTransferYearAssessmentReminderToThePreviousSupervisor() {
		when(supervisorResolver.resolveTransferSupervisor(review, employee)).thenReturn(808L);
		when(notificationRepository.existsByNotificationCode(anyString())).thenReturn(false);

		job.sendAppraisalDeadlineReminders(DUE_DATE.minusDays(2), 3);

		ArgumentCaptor<NotificationDTO> notification = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(notificationService).createNotification(notification.capture());
		assertEquals(808L, notification.getValue().getEmployeeId());
	}

	@Test
	void sendsOverdueSignoffToEmployeeAndEscalatesToSupervisor() {
		review.setStatus(ReviewStatus.MANAGER_ASSESSMENT_COMPLETED);
		review.setEmployeeSignedOffAt(null);
		when(notificationRepository.existsByNotificationCode(anyString())).thenReturn(false);
		when(reminderSettings.getEscalationLevels()).thenReturn(1);

		job.sendAppraisalDeadlineReminders(DUE_DATE.plusDays(1), 3);

		ArgumentCaptor<NotificationDTO> notifications = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(notificationService, times(2)).createNotification(notifications.capture());
		List<Long> recipientIds = notifications.getAllValues().stream().map(NotificationDTO::getEmployeeId).toList();
		assertTrue(recipientIds.contains(EMPLOYEE_ID));
		assertTrue(recipientIds.contains(SUPERVISOR_ID));
		assertTrue(notifications.getAllValues().stream()
				.anyMatch(notification -> notification.getMessage().contains("sign off the appraisal")));
		assertTrue(notifications.getAllValues().stream()
				.allMatch(notification -> notification.getNotificationType().equals("APPRAISAL_OVERDUE")
						&& notification.getPriority().equals("URGENT")));
	}

	@Test
	void doesNotSendWhenNotificationCodeAlreadyExists() {
		when(notificationRepository.existsByNotificationCode(anyString())).thenReturn(true);

		job.sendAppraisalDeadlineReminders(DUE_DATE.minusDays(2), 3);

		verify(notificationService, never()).createNotification(any());
	}

	@Test
	void ignoresReviewsWithoutPendingAction() {
		review.setStatus(ReviewStatus.MANAGER_ASSESSMENT_COMPLETED);
		review.setEmployeeSignedOffAt(java.time.LocalDateTime.now());
		review.setSupervisorSignedOffAt(java.time.LocalDateTime.now());

		job.sendAppraisalDeadlineReminders(DUE_DATE.minusDays(2), 3);

		verify(notificationService, never()).createNotification(any());
	}
}
