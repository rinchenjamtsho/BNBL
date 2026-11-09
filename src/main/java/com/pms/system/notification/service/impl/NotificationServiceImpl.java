package com.pms.system.notification.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Notification;
import com.pms.system.pms.mapper.NotificationMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.NotificationRepository;
import com.pms.system.pms.repository.SystemConfigRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationServiceImpl implements NotificationService {

	private final NotificationRepository notificationRepository;

	private final EmployeeRepository employeeRepository;

	private final NotificationMapper notificationMapper;
	private final SystemConfigRepository systemConfigRepository;
	private final ObjectProvider<JavaMailSender> mailSenderProvider;
	private final Environment environment;

	@Override
	public NotificationDTO createNotification(NotificationDTO dto) {

		log.info("Creating notification: {}", dto.getNotificationCode());

		if (notificationRepository.existsByNotificationCode(dto.getNotificationCode())) {
			throw new RuntimeException("Notification code already exists: " + dto.getNotificationCode());
		}

		Notification notification = notificationMapper.toEntity(dto);

		if (dto.getEmployeeId() != null) {
			Employee employee = employeeRepository.findById(dto.getEmployeeId())
					.orElseThrow(() -> new RuntimeException("Employee not found with ID: " + dto.getEmployeeId()));
			notification.setEmployeeId(employee.getId());
		}

		if (notification.getIsRead() == null) {
			notification.setIsRead(false);
		}

		if (notification.getPriority() == null) {
			notification.setPriority("MEDIUM");
		}

		Notification savedNotification = notificationRepository.save(notification);
		sendEmailNotification(savedNotification);

		log.info("Notification created successfully. ID: {}", savedNotification.getId());

		return notificationMapper.toDTO(savedNotification);
	}

	@Override
	@Transactional(readOnly = true)
	public List<NotificationDTO> getAllNotifications() {
		return notificationRepository.findAll().stream().map(notificationMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public NotificationDTO getNotificationById(Long id) {
		Notification notification = notificationRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Notification not found with ID: " + id));
		return notificationMapper.toDTO(notification);
	}

	@Override
	@Transactional(readOnly = true)
	public List<NotificationDTO> getByEmployeeId(Long employeeId) {
		return notificationRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.map(notificationMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<NotificationDTO> getUnreadNotifications(Long employeeId) {
		return notificationRepository.findByEmployeeIdAndIsReadFalseOrderByCreatedAtDesc(employeeId).stream()
				.map(notificationMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<NotificationDTO> getByNotificationType(String notificationType) {
		return notificationRepository.findByNotificationTypeOrderByCreatedAtDesc(notificationType).stream()
				.map(notificationMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<NotificationDTO> getByPriority(String priority) {
		return notificationRepository.findByPriorityOrderByCreatedAtDesc(priority).stream()
				.map(notificationMapper::toDTO).toList();
	}

	@Override
	public void markAsRead(Long id) {
		log.info("Marking notification as read ID: {}", id);

		Notification notification = notificationRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Notification not found with ID: " + id));

		notification.setIsRead(true);
		notification.setReadAt(LocalDateTime.now());
		notificationRepository.save(notification);

		log.info("Notification marked as read successfully. ID: {}", id);
	}

	@Override
	public void markAllAsRead(Long employeeId) {
		log.info("Marking all notifications as read for employee ID: {}", employeeId);

		List<Notification> notifications = notificationRepository.findByEmployeeIdAndIsReadFalseOrderByCreatedAtDesc(
				employeeId);

		for (Notification notification : notifications) {
			notification.setIsRead(true);
			notification.setReadAt(LocalDateTime.now());
		}

		notificationRepository.saveAll(notifications);

		log.info("All notifications marked as read successfully for employee ID: {}", employeeId);
	}

	@Override
	public void deleteNotification(Long id) {
		log.info("Deleting notification ID: {}", id);

		Notification notification = notificationRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Notification not found with ID: " + id));

		notificationRepository.delete(notification);

		log.info("Notification deleted successfully. ID: {}", id);
	}

	private void sendEmailNotification(Notification notification) {
		boolean enabled = systemConfigRepository.findByConfigKey("notification.email.enabled")
				.map(config -> Boolean.parseBoolean(config.getConfigValue())).orElse(true);
		if (!enabled) {
			return;
		}
		JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
		if (mailSender == null) {
			log.warn("Email notifications are enabled but no SMTP sender is configured.");
			return;
		}
		Employee recipient = employeeRepository.findById(notification.getEmployeeId()).orElse(null);
		if (recipient == null || recipient.getEmail() == null || recipient.getEmail().isBlank()) {
			log.warn("Skipping email notification {} because employee {} has no email address.", notification.getId(),
					notification.getEmployeeId());
			return;
		}
		String from = systemConfigRepository.findByConfigKey("notification.email.from")
				.map(config -> config.getConfigValue()).filter(value -> !value.isBlank())
				.orElse(environment.getProperty("app.mail.from",
						environment.getProperty("SES_FROM_ADDRESS", "system_notification@bnb.bt")));
		if (from.isBlank()) {
			log.warn("Email notifications are enabled but no sender address is configured.");
			return;
		}

		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(recipient.getEmail());
		message.setSubject(notification.getSubject());
		message.setText(notification.getMessage());
		try {
			mailSender.send(message);
		} catch (MailException e) {
			log.error("Failed to send email notification {} to employee {}", notification.getId(),
					notification.getEmployeeId(), e);
		}
	}
}
