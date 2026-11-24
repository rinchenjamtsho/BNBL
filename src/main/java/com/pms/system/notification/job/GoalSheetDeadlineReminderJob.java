package com.pms.system.notification.job;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.notification.service.NotificationReminderSettings;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestReviewer;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.NotificationRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class GoalSheetDeadlineReminderJob {

	private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Thimphu");

	private final GoalSheetRepository goalSheetRepository;
	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackRequestReviewerRepository reviewerRepository;
	private final FeedbackRepository feedbackRepository;
	private final NotificationRepository notificationRepository;
	private final NotificationService notificationService;
	private final NotificationReminderSettings reminderSettings;
	private final EmployeeRepository employeeRepository;

	@Scheduled(cron = "${pms.reminders.goal-sheet-cron:0 0 8 * * *}", zone = "${pms.reminders.zone:Asia/Thimphu}")
	public void sendGoalSheetDeadlineReminders() {
		LocalDateTime now = LocalDateTime.now(BUSINESS_TIME_ZONE);
		LocalDateTime reminderCutoff = now.plusDays(reminderSettings.getReminderDays());
		int escalationLevels = reminderSettings.getEscalationLevels();

		for (GoalSheet sheet : goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc()) {
			if (sheet.getStatus() == null || sheet.getStatus().name().equals("ACCEPTED")) {
				continue;
			}
			LocalDateTime deadline = sheet.getExtendedDeadline() != null
					? sheet.getExtendedDeadline() : sheet.getFinalDeadline();
			if (deadline == null) {
				continue;
			}

			if (!deadline.isBefore(now) && !deadline.isAfter(reminderCutoff)) {
				sendOnce(sheet, sheet.getEmployeeId(), "GOAL_DEADLINE", "Goal sheet deadline approaching",
						"Goal sheet " + sheet.getSheetTitle() + " is due on " + deadline + ".",
						"REMINDER", deadline.toString());
				sendOnce(sheet, sheet.getSupervisorId(), "GOAL_DEADLINE", "Goal sheet deadline approaching",
						"Goal sheet " + sheet.getSheetTitle() + " is due on " + deadline + ".",
						"REMINDER", deadline.toString());
			} else if (deadline.isBefore(now)) {
				sendGoalSheetEscalation(sheet, deadline, escalationLevels);
			}
		}

		for (FeedbackRequest request : feedbackRequestRepository.findByStatusOrderByCreatedAtDesc("PENDING")) {
			if (request.getDeadline() == null) {
				continue;
			}
			boolean overdue = request.getDeadline().isBefore(now);
			boolean approaching = !overdue && !request.getDeadline().isAfter(reminderCutoff);
			if (!overdue && !approaching) {
				continue;
			}

			if (overdue) {
				request.setStatus("EXPIRED");
				feedbackRequestRepository.save(request);
			}
			for (FeedbackRequestReviewer assignment : reviewerRepository.findByFeedbackRequestId(request.getId())) {
				if (feedbackRepository.existsByFeedbackRequestIdAndReviewerId(request.getId(), assignment.getReviewerId())) {
					continue;
				}
				String event = overdue ? "OVERDUE" : "REMINDER";
				String subject = overdue ? "Feedback request overdue" : "Feedback deadline approaching";
				String message = overdue
						? "Your feedback response for request " + request.getRequestCode() + " is overdue."
						: "Your feedback response for request " + request.getRequestCode() + " is due on "
								+ request.getDeadline() + ".";
				sendNotificationOnce("feedback-request:" + request.getId() + ":" + assignment.getReviewerId(),
						assignment.getReviewerId(), overdue ? "FEEDBACK_OVERDUE" : "FEEDBACK_DEADLINE", subject,
						message, "/feedback/my", event, request.getDeadline().toString());
			}
		}
	}

	private void sendOnce(GoalSheet sheet, Long employeeId, String type, String subject, String message,
			String event, String deadlineIdentity) {
		if (employeeId == null) {
			return;
		}
		String identity = event + ":goal-sheet:" + sheet.getId() + ":" + employeeId;
		sendNotificationOnce(identity, employeeId, type, subject, message, "/goal-sheets/all", event, deadlineIdentity);
	}

	private void sendNotificationOnce(String identity, Long employeeId, String type, String subject, String message,
			String link, String event, String deadlineIdentity) {
		if (employeeId == null) {
			return;
		}
		identity = identity + ":" + deadlineIdentity;
		String code = "DL" + UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8))
				.toString().replace("-", "").substring(0, 22);
		if (notificationRepository.existsByNotificationCode(code)) {
			return;
		}

		NotificationDTO notification = new NotificationDTO();
		notification.setNotificationCode(code);
		notification.setEmployeeId(employeeId);
		notification.setNotificationType(type);
		notification.setSubject(subject);
		notification.setMessage(message);
		notification.setPriority(event.equals("OVERDUE") ? "URGENT" : "HIGH");
		notification.setLink(link);
		try {
			notificationService.createNotification(notification);
		} catch (RuntimeException e) {
			log.warn("Could not create {} notification for employee {}: {}", event, employeeId, e.getMessage());
		}
	}

	private void sendGoalSheetEscalation(GoalSheet sheet, LocalDateTime deadline, int escalationLevels) {
		Long supervisorId = sheet.getSupervisorId();
		Set<Long> notifiedSupervisors = new HashSet<>();
		for (int level = 0; level < escalationLevels && supervisorId != null
				&& notifiedSupervisors.add(supervisorId); level++) {
			sendOnce(sheet, supervisorId, "GOAL_OVERDUE", "Goal sheet overdue",
					"Goal sheet " + sheet.getSheetTitle() + " passed its deadline on " + deadline + ".",
					"OVERDUE", deadline.toString());
			Employee supervisor = employeeRepository.findById(supervisorId).orElse(null);
			supervisorId = supervisor == null ? null : supervisor.getManagerId();
		}
	}
}
