package com.pms.system.notification.job;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.notification.service.NotificationReminderSettings;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.performancereview.service.PerformanceReviewSupervisorResolver;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.NotificationRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.SystemConfigRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AppraisalDeadlineReminderJobTest {

	@Mock private PerformanceCycleRepository performanceCycleRepository;
	@Mock private PerformancePlanRepository performancePlanRepository;
	@Mock private PerformanceReviewRepository performanceReviewRepository;
	@Mock private EmployeeRepository employeeRepository;
	@Mock private NotificationRepository notificationRepository;
	@Mock private NotificationService notificationService;
	@Mock private SystemConfigRepository systemConfigRepository;
	@Mock private NotificationReminderSettings reminderSettings;
	@Mock private PerformanceReviewSupervisorResolver supervisorResolver;

	@InjectMocks
	private AppraisalDeadlineReminderJob job;

	private static final LocalDate TODAY = LocalDate.of(2026, Month.JANUARY, 15);
	private static final LocalDateTime SIGNED_OFF_AT = LocalDateTime.of(2026, Month.JANUARY, 15, 9, 0);

	@BeforeEach
	void setUp() {
		when(reminderSettings.getReminderDays()).thenReturn(3);
		when(reminderSettings.getEscalationLevels()).thenReturn(1);
	}

	@Test
	void scheduledJobStopsWhenDisabled() {
		SystemConfig disabled = new SystemConfig();
		disabled.setConfigValue("false");
		when(systemConfigRepository.findByConfigKey("notification.appraisal_deadline.enabled"))
				.thenReturn(Optional.of(disabled));

		job.sendAppraisalDeadlineReminders();

		verify(performanceCycleRepository, never()).findByActiveTrueOrderByPerformanceYearDescStartDateDesc();
	}

	@Test
	void scheduledJobStartsWhenEnabledAndNoCyclesExist() {
		SystemConfig enabled = new SystemConfig();
		enabled.setConfigValue("true");
		when(systemConfigRepository.findByConfigKey("notification.appraisal_deadline.enabled"))
				.thenReturn(Optional.of(enabled));
		when(performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc())
				.thenReturn(List.of());

		job.sendAppraisalDeadlineReminders();

		verify(performanceCycleRepository).findByActiveTrueOrderByPerformanceYearDescStartDateDesc();
		verify(performancePlanRepository, never()).findByPerformanceCycleIdOrderByCreatedAtDesc(any());
	}

	@Test
	void sendsDraftReminderAndSkipsDuplicateNotification() {
		PerformanceCycle cycle = cycle(1L, TODAY.plusDays(2));
		PerformancePlan plan = plan(10L, 1L, 20L);
		PerformanceReview review = review(100L, 10L, ReviewStatus.DRAFT);

		when(performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc())
				.thenReturn(List.of(cycle));
		when(performancePlanRepository.findByPerformanceCycleIdOrderByCreatedAtDesc(1L))
				.thenReturn(List.of(plan));
		when(performanceReviewRepository.findByPerformancePlanIdIn(List.of(10L)))
				.thenReturn(List.of(review));
		Employee employee = employee(20L, "Tshering", 30L);
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(employee));
		when(supervisorResolver.resolveTransferSupervisor(review, employee)).thenReturn(null);
		when(notificationRepository.existsByNotificationCode(any())).thenReturn(true);

		job.sendAppraisalDeadlineReminders(TODAY, 3);

		verify(notificationService, never()).createNotification(any());
	}

	@Test
	void sendsOverdueReminderAndEscalationToSupervisor() {
		PerformanceCycle cycle = cycle(1L, TODAY.minusDays(1));
		PerformancePlan plan = plan(10L, 1L, 20L);
		PerformanceReview review = review(100L, 10L, ReviewStatus.DRAFT);

		when(performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc())
				.thenReturn(List.of(cycle));
		when(performancePlanRepository.findByPerformanceCycleIdOrderByCreatedAtDesc(1L))
				.thenReturn(List.of(plan));
		when(performanceReviewRepository.findByPerformancePlanIdIn(List.of(10L)))
				.thenReturn(List.of(review));
		Employee employee = employee(20L, "Tshering", 30L);
		Employee supervisor = employee(30L, "Sonam", null);
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(30L)).thenReturn(Optional.of(supervisor));
		when(supervisorResolver.resolveTransferSupervisor(review, employee)).thenReturn(null);
		when(notificationRepository.existsByNotificationCode(any())).thenReturn(false);

		job.sendAppraisalDeadlineReminders(TODAY, 3);

		ArgumentCaptor<NotificationDTO> captor = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(notificationService, org.mockito.Mockito.times(2)).createNotification(captor.capture());
		assertTrue(captor.getAllValues().stream()
				.allMatch(dto -> "APPRAISAL_OVERDUE".equals(dto.getNotificationType())));
		assertTrue(captor.getAllValues().stream()
				.allMatch(dto -> dto.getMessage().contains("(overdue)")));
	}

	@Test
	void routesEveryPendingStatusAndHandlesSignedOffStates() {
		PerformanceCycle cycle = cycle(1L, TODAY.plusDays(1));
		PerformancePlan plan = plan(10L, 1L, 20L);

		PerformanceReview osm = review(101L, 10L, ReviewStatus.OSM_REVIEW_PENDING);
		osm.setOsmReviewerId(41L);
		PerformanceReview hr = review(102L, 10L, ReviewStatus.HR_CHIEF_REVIEW_PENDING);
		hr.setHrChiefReviewerId(42L);
		PerformanceReview supervisor = review(103L, 10L, ReviewStatus.SUPERVISOR_REVIEW_PENDING);
		PerformanceReview completedSelf = review(104L, 10L, ReviewStatus.SELF_ASSESSMENT_COMPLETED);
		PerformanceReview employeeSignoff = review(105L, 10L, ReviewStatus.MANAGER_ASSESSMENT_COMPLETED);
		PerformanceReview supervisorSignoff = review(106L, 10L, ReviewStatus.MANAGER_ASSESSMENT_COMPLETED);
		supervisorSignoff.setEmployeeSignedOffAt(SIGNED_OFF_AT);
		PerformanceReview noSignoffAction = review(107L, 10L, ReviewStatus.MANAGER_ASSESSMENT_COMPLETED);
		noSignoffAction.setEmployeeSignedOffAt(SIGNED_OFF_AT);
		noSignoffAction.setSupervisorSignedOffAt(SIGNED_OFF_AT);
		PerformanceReview feedback = review(108L, 10L, ReviewStatus.FEEDBACK_360_PENDING);
		PerformanceReview submitted = review(109L, 10L, ReviewStatus.SUBMITTED);
		PerformanceReview completed = review(110L, 10L, ReviewStatus.COMPLETED);

		when(performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc())
				.thenReturn(List.of(cycle));
		when(performancePlanRepository.findByPerformanceCycleIdOrderByCreatedAtDesc(1L))
				.thenReturn(List.of(plan));
		when(performanceReviewRepository.findByPerformancePlanIdIn(List.of(10L)))
				.thenReturn(List.of(osm, hr, supervisor, completedSelf, employeeSignoff, supervisorSignoff,
						noSignoffAction, feedback, submitted, completed));
		Employee employee = employee(20L, "Tshering", 30L);
		Employee osmReviewer = employee(41L, "OSM", null);
		Employee hrReviewer = employee(42L, "HR", null);
		Employee supervisorEmployee = employee(30L, "Sonam", null);
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(41L)).thenReturn(Optional.of(osmReviewer));
		when(employeeRepository.findById(42L)).thenReturn(Optional.of(hrReviewer));
		when(employeeRepository.findById(30L)).thenReturn(Optional.of(supervisorEmployee));
		when(supervisorResolver.resolveTransferSupervisor(any(PerformanceReview.class), any(Employee.class)))
				.thenReturn(null);
		when(notificationRepository.existsByNotificationCode(any())).thenReturn(false);

		job.sendAppraisalDeadlineReminders(TODAY, 3);

		verify(notificationService, org.mockito.Mockito.atLeastOnce()).createNotification(any());
	}

	@Test
	void skipsMissingEmployeesAndContainsNotificationFailures() {
		PerformanceCycle cycle = cycle(1L, TODAY);
		PerformancePlan plan = plan(10L, 1L, 20L);
		PerformanceReview review = review(100L, 10L, ReviewStatus.DRAFT);
		review.setFinalRatingReleasedAt(null);

		when(performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc())
				.thenReturn(List.of(cycle));
		when(performancePlanRepository.findByPerformanceCycleIdOrderByCreatedAtDesc(1L))
				.thenReturn(List.of(plan));
		when(performanceReviewRepository.findByPerformancePlanIdIn(List.of(10L)))
				.thenReturn(List.of(review));
		when(employeeRepository.findById(20L)).thenReturn(Optional.empty());

		job.sendAppraisalDeadlineReminders(TODAY, 3);

		verify(notificationService, never()).createNotification(any());

		Employee employee = employee(20L, null, null);
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(employee));
		when(notificationRepository.existsByNotificationCode(any())).thenReturn(false);
		when(notificationService.createNotification(any())).thenThrow(new IllegalStateException("offline"));

		assertDoesNotThrow(() -> job.sendAppraisalDeadlineReminders(TODAY, 3));
	}

	private static PerformanceCycle cycle(Long id, LocalDate appraisalEndDate) {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(id);
		cycle.setCycleName("Annual 2026");
		cycle.setAppraisalEndDate(appraisalEndDate);
		return cycle;
	}

	private static PerformancePlan plan(Long id, Long cycleId, Long employeeId) {
		PerformancePlan plan = new PerformancePlan();
		plan.setId(id);
		plan.setPerformanceCycleId(cycleId);
		plan.setEmployeeId(employeeId);
		return plan;
	}

	private static PerformanceReview review(Long id, Long planId, ReviewStatus status) {
		PerformanceReview review = new PerformanceReview();
		review.setId(id);
		review.setPerformancePlanId(planId);
		review.setStatus(status);
		review.setContractPositionReview(false);
		return review;
	}

	private static Employee employee(Long id, String name, Long managerId) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeName(name);
		employee.setManagerId(managerId);
		return employee;
	}
}
