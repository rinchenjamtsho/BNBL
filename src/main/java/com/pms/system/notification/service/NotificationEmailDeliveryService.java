package com.pms.system.notification.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.enums.NotificationDeliveryStatus;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Notification;
import com.pms.system.pms.entity.NotificationDelivery;
import com.pms.system.pms.repository.NotificationDeliveryRepository;
import com.pms.system.pms.repository.NotificationRepository;
import com.pms.system.pms.repository.SystemConfigRepository;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class NotificationEmailDeliveryService {

	private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Thimphu");
	private static final int MAX_AUTOMATIC_ATTEMPTS = 5;
	private static final List<Integer> RETRY_DELAY_MINUTES = List.of(1, 5, 30, 120, 720);
	private static final List<NotificationDeliveryStatus> CLAIMABLE_STATUSES =
			List.of(NotificationDeliveryStatus.PENDING, NotificationDeliveryStatus.FAILED);

	private final NotificationDeliveryRepository deliveryRepository;
	private final NotificationRepository notificationRepository;
	private final EmployeeRepository employeeRepository;
	private final SystemConfigRepository systemConfigRepository;
	private final ObjectProvider<JavaMailSender> mailSenderProvider;
	private final Environment environment;

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void enqueue(Notification notification) {
		if (!isEmailEnabled(notification)) {
			return;
		}
		Optional<NotificationDelivery> existing = deliveryRepository
				.findByNotificationIdAndChannel(notification.getId(), "EMAIL");
		if (existing.isPresent()) {
			return;
		}
		scheduleDelivery(notification, LocalDateTime.now(BUSINESS_TIME_ZONE));
	}

	@Transactional(readOnly = true)
	public List<Long> findDueDeliveryIds() {
		LocalDateTime now = LocalDateTime.now(BUSINESS_TIME_ZONE);
		return deliveryRepository.findTop100ByStatusInAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(
				CLAIMABLE_STATUSES, now).stream().map(NotificationDelivery::getId).toList();
	}

	public void processDueDelivery(Long deliveryId) {
		processDelivery(deliveryId, LocalDateTime.now(BUSINESS_TIME_ZONE));
	}

	public NotificationDelivery retryDelivery(Long deliveryId) {
		NotificationDelivery delivery = deliveryRepository.findById(deliveryId)
				.orElseThrow(() -> new IllegalArgumentException("Notification delivery not found: " + deliveryId));
		if (delivery.getStatus() != NotificationDeliveryStatus.FAILED) {
			throw new IllegalStateException("Only failed email deliveries can be retried manually.");
		}

		LocalDateTime now = LocalDateTime.now(BUSINESS_TIME_ZONE);
		Notification notification = notificationRepository.findById(delivery.getNotificationId())
				.orElseThrow(() -> new IllegalStateException(
						"Notification not found for delivery " + deliveryId + "."));
		if (!isEmailEnabled(notification)) {
			throw new IllegalStateException("Email delivery is disabled for this notification.");
		}
		delivery.setStatus(NotificationDeliveryStatus.PENDING);
		delivery.setNextAttemptAt(getNextAllowedDeliveryTime(notification, now));
		deliveryRepository.save(delivery);
		if (isEmailEnabled(notification) && !delivery.getNextAttemptAt().isAfter(now)) {
			processDelivery(deliveryId, now);
		}
		return deliveryRepository.findById(deliveryId).orElseThrow();
	}

	void enqueue(Notification notification, LocalDateTime now) {
		if (!isEmailEnabled(notification)) {
			return;
		}
		if (deliveryRepository.findByNotificationIdAndChannel(notification.getId(), "EMAIL").isPresent()) {
			return;
		}
		scheduleDelivery(notification, now);
	}

	private void scheduleDelivery(Notification notification, LocalDateTime now) {
		NotificationDelivery delivery = new NotificationDelivery();
		delivery.setNotificationId(notification.getId());
		delivery.setChannel("EMAIL");
		delivery.setStatus(NotificationDeliveryStatus.PENDING);
		try {
			delivery.setNextAttemptAt(getNextAllowedDeliveryTime(notification, now));
		} catch (IllegalStateException e) {
			delivery.setStatus(NotificationDeliveryStatus.FAILED);
			delivery.setLastError(truncate(e.getMessage(), 2000));
			deliveryRepository.save(delivery);
			log.error("Unable to schedule email delivery for notification {} because notification settings are invalid.",
					notification.getId(), e);
			return;
		}
		NotificationDelivery saved = deliveryRepository.save(delivery);
		if (!saved.getNextAttemptAt().isAfter(now)) {
			processDelivery(saved.getId(), now);
		}
	}

	private void processDelivery(Long deliveryId, LocalDateTime now) {
		if (deliveryRepository.claimForProcessing(deliveryId, CLAIMABLE_STATUSES,
				NotificationDeliveryStatus.PROCESSING, now) == 0) {
			return;
		}
		NotificationDelivery delivery = deliveryRepository.findById(deliveryId).orElseThrow();
		Notification notification = notificationRepository.findById(delivery.getNotificationId())
				.orElseThrow(() -> new IllegalStateException(
						"Notification not found for delivery " + deliveryId + "."));
		if (!isEmailEnabled(notification)) {
			delivery.setStatus(NotificationDeliveryStatus.CANCELLED);
			delivery.setNextAttemptAt(null);
			delivery.setLastError(null);
			deliveryRepository.save(delivery);
			return;
		}
		Employee recipient = employeeRepository.findById(notification.getEmployeeId()).orElse(null);
		if (recipient == null || recipient.getEmail() == null || recipient.getEmail().isBlank()) {
			markFailed(delivery, "Recipient employee or email address is missing.", now);
			return;
		}
		JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
		if (mailSender == null) {
			markFailed(delivery, "Email notifications are enabled but no SMTP sender is configured.", now);
			return;
		}

		String from = getConfigValue("notification.email.from", "");
		if (from.isBlank()) {
			from = Optional.ofNullable(environment.getProperty("app.mail.from")).filter(value -> !value.isBlank())
					.orElseGet(() -> Optional.ofNullable(environment.getProperty("SES_FROM_ADDRESS"))
							.filter(value -> !value.isBlank()).orElse("system_notification@bnb.bt"));
		}
		if (from.isBlank()) {
			markFailed(delivery, "No sender address is configured for email notifications.", now);
			return;
		}
		try {
			InternetAddress sender = new InternetAddress(from, true);
			sender.validate();
		} catch (AddressException e) {
			markFailed(delivery, "Configured sender address is invalid.", now);
			return;
		}

		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(recipient.getEmail());
		message.setSubject(render(getConfigValue("notification.email.subject.template", "{subject}"),
				notification, getEmailMessage(notification), true));
		message.setText(render(getConfigValue("notification.email.body.template", "{message}\n\nOpen: {link}"),
				notification, getEmailMessage(notification), false));
		delivery.setLastAttemptAt(now);
		try {
			mailSender.send(message);
			delivery.setAttemptCount(delivery.getAttemptCount() + 1);
			delivery.setStatus(NotificationDeliveryStatus.SENT);
			delivery.setLastError(null);
			delivery.setNextAttemptAt(null);
			delivery.setSentAt(now);
			deliveryRepository.save(delivery);
		} catch (MailException e) {
			markFailed(delivery, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), now);
			log.error("Failed to send email notification {} to employee {}", notification.getId(),
					notification.getEmployeeId(), e);
		}
	}

	private void markFailed(NotificationDelivery delivery, String error, LocalDateTime now) {
		delivery.setAttemptCount(delivery.getAttemptCount() + 1);
		delivery.setLastAttemptAt(now);
		delivery.setLastError(truncate(error, 2000));
		delivery.setStatus(NotificationDeliveryStatus.FAILED);
		if (delivery.getAttemptCount() < MAX_AUTOMATIC_ATTEMPTS) {
			delivery.setNextAttemptAt(now.plusMinutes(RETRY_DELAY_MINUTES.get(delivery.getAttemptCount() - 1)));
		} else {
			delivery.setNextAttemptAt(null);
		}
		deliveryRepository.save(delivery);
	}

	private LocalDateTime getNextAllowedDeliveryTime(Notification notification, LocalDateTime now) {
		if ("URGENT".equalsIgnoreCase(notification.getPriority())) {
			return now;
		}
		LocalTime quietStart = parseQuietHour("notification.quiet_hours.start", "18:00");
		LocalTime quietEnd = parseQuietHour("notification.quiet_hours.end", "09:00");
		LocalTime currentTime = now.toLocalTime();
		if (quietStart.equals(quietEnd)) {
			return now;
		}
		boolean quietHours = quietStart.isBefore(quietEnd)
				? !currentTime.isBefore(quietStart) && currentTime.isBefore(quietEnd)
				: !currentTime.isBefore(quietStart) || currentTime.isBefore(quietEnd);
		if (!quietHours) {
			return now;
		}
		LocalDate endDate = quietStart.isAfter(quietEnd) && !currentTime.isBefore(quietStart)
				? now.toLocalDate().plusDays(1) : now.toLocalDate();
		return LocalDateTime.of(endDate, quietEnd);
	}

	private LocalTime parseQuietHour(String key, String defaultValue) {
		String value = getConfigValue(key, defaultValue);
		try {
			return LocalTime.parse(value);
		} catch (RuntimeException e) {
			throw new IllegalStateException("Invalid notification quiet-hour setting for " + key + ".", e);
		}
	}

	private String render(String template, Notification notification, String emailMessage, boolean subject) {
		String baseUrl = stripTrailingSlashes(Optional.ofNullable(getConfigValue("notification.email.base-url",
				environment.getProperty("app.base-url", ""))).orElse(""));
		String link = notification.getLink() == null ? "" : notification.getLink();
		if (!baseUrl.isBlank() && link.startsWith("/")) {
			link = baseUrl + link;
		}
		String rendered = template.replace("{subject}", Optional.ofNullable(notification.getSubject()).orElse(""))
				.replace("{message}", emailMessage)
				.replace("{link}", link);
		return subject ? rendered.replace('\r', ' ').replace('\n', ' ').trim() : rendered;
	}


	private static String stripTrailingSlashes(String value) {
		int end = value.length();
		while (end > 0 && value.charAt(end - 1) == '/') {
			end--;
		}
		return value.substring(0, end);
	}

	private String getEmailMessage(Notification notification) {
		if ("FINAL_RATING_RELEASED".equals(notification.getNotificationType())) {
			return "Your final performance rating is available in PMS. Sign in to view it.";
		}
		return Optional.ofNullable(notification.getMessage()).orElse("");
	}

	private boolean isEmailEnabled(Notification notification) {
		if ("FINAL_RATING_RELEASED".equals(notification.getNotificationType())) {
			return true;
		}
		return Boolean.parseBoolean(getConfigValue("notification.email.enabled", "true"))
				&& isNotificationTypeEnabled(notification);
	}

	private boolean isNotificationTypeEnabled(Notification notification) {
		String type = notification.getNotificationType();
		if ("FINAL_RATING_RELEASED".equals(type)) {
			return true;
		}
		if (type != null && type.startsWith("GOAL_")) {
			return Boolean.parseBoolean(getConfigValue("notification.goal_approval.enabled", "true"));
		}
		if (type != null && type.startsWith("FEEDBACK_")) {
			return Boolean.parseBoolean(getConfigValue("notification.feedback_request.enabled", "true"));
		}
		if (type != null && type.startsWith("APPRAISAL_")) {
			return Boolean.parseBoolean(getConfigValue("notification.appraisal_deadline.enabled", "true"));
		}
		if (type != null && type.startsWith("CHECK_IN_")) {
			return Boolean.parseBoolean(getConfigValue("notification.check_in_reminder.enabled", "true"));
		}
		return true;
	}

	private String getConfigValue(String key, String defaultValue) {
		return systemConfigRepository.findByConfigKey(key)
				.map(config -> config.getConfigValue()).filter(value -> value != null)
				.orElse(defaultValue);
	}

	private String truncate(String value, int maxLength) {
		if (value == null) {
			return "";
		}
		return value.length() <= maxLength ? value : value.substring(0, maxLength);
	}
}
