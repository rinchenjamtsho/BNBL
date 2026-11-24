package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Notification;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

	Optional<Notification> findByNotificationCode(String notificationCode);

	boolean existsByNotificationCode(String notificationCode);

	List<Notification> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

	List<Notification> findByEmployeeIdAndInAppVisibleTrueOrderByCreatedAtDesc(Long employeeId);

	List<Notification> findByEmployeeIdAndIsReadFalseOrderByCreatedAtDesc(Long employeeId);

	List<Notification> findByEmployeeIdAndInAppVisibleTrueAndIsReadFalseOrderByCreatedAtDesc(Long employeeId);

	long countByEmployeeIdAndIsReadFalse(Long employeeId);

	long countByEmployeeIdAndInAppVisibleTrueAndIsReadFalse(Long employeeId);

	List<Notification> findByNotificationTypeOrderByCreatedAtDesc(String notificationType);

	List<Notification> findByPriorityOrderByCreatedAtDesc(String priority);
}
