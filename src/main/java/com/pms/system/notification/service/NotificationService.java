package com.pms.system.notification.service;

import java.util.List;

import com.pms.system.pms.dto.NotificationDTO;

public interface NotificationService {

	NotificationDTO createNotification(NotificationDTO dto);

	List<NotificationDTO> getAllNotifications();

	NotificationDTO getNotificationById(Long id);

	List<NotificationDTO> getByEmployeeId(Long employeeId);

	List<NotificationDTO> getUnreadNotifications(Long employeeId);

	List<NotificationDTO> getByNotificationType(String notificationType);

	List<NotificationDTO> getByPriority(String priority);

	void markAsRead(Long id);

	void markAllAsRead(Long employeeId);

	void deleteNotification(Long id);
}
