package com.pms.system.notification.job;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.NotificationDTO;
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

	private final GoalSheetRepository goalSheetRepository;
	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackRequestReviewerRepository reviewerRepository;
	private final FeedbackRepository feedbackRepository;
	private final NotificationRepository notificationRepository;
	private final NotificationService notificationService;

	@Scheduled(cron = "${pms.reminders.goal-sheet-cron:0 0 8 * * *}", zone = "${pms.reminders.zone:Asia/Thimphu}")
	public void sendGoalSheetDeadlineReminders() {
		LocalDateTime now = LocalDateTime.now();
		LocalDateTime reminderCutoff = now.plusDays(3);

		for (GoalSheet sheet : goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc()) {
			if (sheet.getStatus() == null || sheet.getStatus().name().equals("ACCEPTED")) {
				continue;
			}
			LocalDateTime deadline = sheet.getExtendedDeadline() != null ? sheet.getExtendedDeadline() : sheet.getFinalDeadline();
			if (deadline == null) {
				continue;
			}

			if (!deadline.isBefore(now) && !deadline.isAfter(reminderCutoff)) {
				sendOnce(sheet, sheet.getEmployeeId(), "GOAL_DEADLINE", "Goal sheet deadline approaching",
						"Goal sheet " + sheet.getSheetTitle() + " is due on " + deadline + ".", "REMINDER", now.toLocalDate());
				sendOnce(sheet, sheet.getSupervisorId(), "GOAL_DEADLINE", "Goal sheet deadline approaching",
						"Goal sheet " + sheet.getSheetTitle() + " is due on " + deadline + ".", "REMINDER", now.toLocalDate());
			} else if (deadline.isBefore(now)) {
				sendOnce(sheet, sheet.getSupervisorId(), "GOAL_OVERDUE", "Goal sheet overdue",
						"Goal sheet " + sheet.getSheetTitle() + " passed its deadline on " + deadline + ".", "OVERDUE", now.toLocalDate());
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
						message, "/feedback/my", event, now.toLocalDate());
			}
		}
	}

	private void sendOnce(GoalSheet sheet, Long employeeId, String type, String subject, String message,
			String event, LocalDate date) {
		if (employeeId == null) {
			return;
		}
		String identity = event + ":goal-sheet:" + sheet.getId() + ":" + employeeId;
		sendNotificationOnce(identity, employeeId, type, subject, message, "/goal-sheets/all", event, date);
	}

	private void sendNotificationOnce(String identity, Long employeeId, String type, String subject, String message,
			String link, String event, LocalDate date) {
		if (employeeId == null) {
			return;
		}
		identity = identity + ":" + date;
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
}
