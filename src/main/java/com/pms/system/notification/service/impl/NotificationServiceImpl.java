package com.pms.system.notification.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Notification;
import com.pms.system.pms.mapper.NotificationMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.NotificationRepository;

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
}
