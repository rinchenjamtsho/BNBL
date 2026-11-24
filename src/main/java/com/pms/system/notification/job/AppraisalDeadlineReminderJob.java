package com.pms.system.notification.job;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.notification.service.NotificationReminderSettings;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.performancereview.service.PerformanceReviewSupervisorResolver;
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

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class AppraisalDeadlineReminderJob {

	private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Thimphu");
	private static final String REVIEW_LINK = "/performance-reviews/all";

	private final PerformanceCycleRepository performanceCycleRepository;
	private final PerformancePlanRepository performancePlanRepository;
	private final PerformanceReviewRepository performanceReviewRepository;
	private final EmployeeRepository employeeRepository;
	private final NotificationRepository notificationRepository;
	private final NotificationService notificationService;
	private final SystemConfigRepository systemConfigRepository;
	private final NotificationReminderSettings reminderSettings;
	private final PerformanceReviewSupervisorResolver supervisorResolver;

	@Scheduled(cron = "${pms.reminders.appraisal-cron:0 0 8 * * *}", zone = "${pms.reminders.zone:Asia/Thimphu}")
	public void sendAppraisalDeadlineReminders() {
		boolean enabled = systemConfigRepository.findByConfigKey("notification.appraisal_deadline.enabled")
				.map(config -> Boolean.parseBoolean(config.getConfigValue())).orElse(true);
		if (!enabled) {
			return;
		}
		sendAppraisalDeadlineReminders(LocalDate.now(BUSINESS_TIME_ZONE), reminderSettings.getReminderDays());
	}

	void sendAppraisalDeadlineReminders(LocalDate today, int reminderDays) {
		LocalDate reminderCutoff = today.plusDays(reminderDays);
		int escalationLevels = reminderSettings.getEscalationLevels();
		List<PerformanceCycle> cycles = performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc()
				.stream()
				.filter(cycle -> cycle.getAppraisalEndDate() != null
						&& !cycle.getAppraisalEndDate().isAfter(reminderCutoff))
				.toList();

		Map<Long, PerformanceCycle> cyclesById = new HashMap<>();
		Map<Long, PerformancePlan> plansById = new HashMap<>();
		List<Long> planIds = new ArrayList<>();
		for (PerformanceCycle cycle : cycles) {
			cyclesById.put(cycle.getId(), cycle);
			for (PerformancePlan plan : performancePlanRepository.findByPerformanceCycleIdOrderByCreatedAtDesc(cycle.getId())) {
				plansById.put(plan.getId(), plan);
				planIds.add(plan.getId());
			}
		}
		if (planIds.isEmpty()) {
			return;
		}

		Map<Long, Employee> employeesById = new HashMap<>();
		for (PerformanceReview review : performanceReviewRepository.findByPerformancePlanIdIn(planIds)) {
			if (review.getFinalRatingReleasedAt() != null || review.getStatus() == null
					|| review.getStatus() == ReviewStatus.COMPLETED) {
				continue;
			}
			PerformancePlan plan = plansById.get(review.getPerformancePlanId());
			if (plan == null) {
				continue;
			}
			PerformanceCycle cycle = cyclesById.get(plan.getPerformanceCycleId());
			if (cycle == null) {
				continue;
			}
			LocalDate dueDate = cycle.getAppraisalEndDate();
			boolean overdue = dueDate.isBefore(today);
			if (!overdue && dueDate.isAfter(reminderCutoff)) {
				continue;
			}

			Employee subject = employeesById.computeIfAbsent(plan.getEmployeeId(),
					id -> employeeRepository.findById(id).orElse(null));
			if (subject == null) {
				log.warn("Skipping appraisal deadline notification for review {} because employee {} was not found.",
						review.getId(), plan.getEmployeeId());
				continue;
			}
			PendingAction pendingAction = getPendingAction(review, subject);
			if (pendingAction != null) {
				sendOnce(review, cycle, subject, pendingAction.employeeId(), pendingAction.description(), dueDate, overdue);
			}
			if (overdue) {
				sendSupervisorEscalations(review, cycle, subject, pendingAction, dueDate, employeesById,
						escalationLevels);
			}
		}
	}

	private void sendSupervisorEscalations(PerformanceReview review, PerformanceCycle cycle, Employee subject,
			PendingAction pendingAction, LocalDate dueDate, Map<Long, Employee> employeesById, int escalationLevels) {
		Long supervisorId = assignedSupervisorId(review, subject);
		Set<Long> visited = new HashSet<>();
		for (int level = 0; level < escalationLevels && supervisorId != null
				&& visited.add(supervisorId); level++) {
			if (pendingAction == null || !supervisorId.equals(pendingAction.employeeId())) {
				sendOnce(review, cycle, subject, supervisorId,
						"follow up on the overdue appraisal review", dueDate, true);
			}
			Employee supervisor = employeesById.computeIfAbsent(supervisorId,
					id -> employeeRepository.findById(id).orElse(null));
			supervisorId = supervisor == null ? null : supervisor.getManagerId();
		}
	}

	private PendingAction getPendingAction(PerformanceReview review, Employee subject) {
		return switch (review.getStatus()) {
			case DRAFT -> pendingAction(subject.getId(), "complete the self-assessment");
			case OSM_REVIEW_PENDING -> pendingAction(review.getOsmReviewerId(), "complete the OSM review");
			case HR_CHIEF_REVIEW_PENDING -> pendingAction(review.getHrChiefReviewerId(), "complete the HR Chief review");
			case SUPERVISOR_REVIEW_PENDING, SELF_ASSESSMENT_COMPLETED -> pendingAction(
					assignedSupervisorId(review, subject),
					"complete the supervisor assessment");
			case MANAGER_ASSESSMENT_COMPLETED -> {
				if (review.getEmployeeSignedOffAt() == null) {
					yield pendingAction(subject.getId(), "sign off the appraisal");
				}
				if (review.getSupervisorSignedOffAt() == null) {
					yield pendingAction(
							assignedSupervisorId(review, subject),
							"complete the supervisor sign-off");
				}
				yield null;
			}
			case FEEDBACK_360_PENDING, SUBMITTED, COMPLETED -> null;
		};
	}

	private Long assignedSupervisorId(PerformanceReview review, Employee subject) {
		if (Boolean.TRUE.equals(review.getContractPositionReview())) {
			return review.getFinalSupervisorId();
		}
		Long transferSupervisorId = supervisorResolver.resolveTransferSupervisor(review, subject);
		if (transferSupervisorId != null) {
			return transferSupervisorId;
		}
		return review.getFinalSupervisorId() != null ? review.getFinalSupervisorId() : subject.getManagerId();
	}

	private PendingAction pendingAction(Long employeeId, String description) {
		return employeeId == null ? null : new PendingAction(employeeId, description);
	}

	private void sendOnce(PerformanceReview review, PerformanceCycle cycle, Employee subject, Long recipientId,
			String requiredAction, LocalDate dueDate, boolean overdue) {
		String event = overdue ? "OVERDUE" : "REMINDER";
		String identity = "appraisal:" + review.getId() + ":" + recipientId + ":" + event + ":" + dueDate;
		String code = "DL" + UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8))
				.toString().replace("-", "").substring(0, 22);
		if (notificationRepository.existsByNotificationCode(code)) {
			return;
		}

		String employeeName = subject.getEmployeeName() == null ? "employee " + subject.getId()
				: subject.getEmployeeName();
		String subjectLine = overdue ? "Appraisal review overdue" : "Appraisal deadline approaching";
		String message = "Action required: " + requiredAction + " for the appraisal of " + employeeName + " in "
				+ cycle.getCycleName() + " by " + dueDate + (overdue ? " (overdue)." : ".");

		NotificationDTO notification = new NotificationDTO();
		notification.setNotificationCode(code);
		notification.setEmployeeId(recipientId);
		notification.setNotificationType(overdue ? "APPRAISAL_OVERDUE" : "APPRAISAL_DEADLINE");
		notification.setSubject(subjectLine);
		notification.setMessage(message);
		notification.setPriority(overdue ? "URGENT" : "HIGH");
		notification.setLink(REVIEW_LINK);
		try {
			notificationService.createNotification(notification);
		} catch (RuntimeException e) {
			log.warn("Could not create {} notification for performance review {} and employee {}: {}",
					event, review.getId(), recipientId, e.getMessage());
		}
	}

	private record PendingAction(Long employeeId, String description) {
	}
}
