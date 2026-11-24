package com.pms.system.notification.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.notification.event.NotificationCreatedEvent;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Notification;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.mapper.NotificationMapper;
import com.pms.system.pms.repository.NotificationRepository;
import com.pms.system.pms.repository.SystemConfigRepository;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

	private static final Long EMPLOYEE_ID = 101L;

	@Mock
	private NotificationRepository notificationRepository;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private NotificationMapper notificationMapper;
	@Mock
	private ApplicationEventPublisher eventPublisher;
	@Mock
	private SystemConfigRepository systemConfigRepository;

	@InjectMocks
	private NotificationServiceImpl notificationService;

	private NotificationDTO dto;
	private Notification notification;

	@BeforeEach
	void setUp() {
		dto = new NotificationDTO();
		dto.setNotificationCode("NTF-PREFERENCE-TEST");
		dto.setEmployeeId(EMPLOYEE_ID);
		dto.setNotificationType("GOAL_APPROVAL");

		notification = new Notification();
		notification.setNotificationCode(dto.getNotificationCode());
		notification.setEmployeeId(EMPLOYEE_ID);
		notification.setNotificationType(dto.getNotificationType());

		Employee employee = new Employee();
		employee.setId(EMPLOYEE_ID);
		when(notificationRepository.existsByNotificationCode(anyString())).thenReturn(false);
		when(notificationMapper.toEntity(dto)).thenReturn(notification);
		when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee));
		when(notificationRepository.save(notification)).thenReturn(notification);
		when(notificationMapper.toDTO(notification)).thenReturn(dto);
	}

	@Test
	void keepsNotificationVisibleWhenTheTypePreferenceIsEnabled() {
		notificationService.createNotification(dto);

		assertTrue(notification.getInAppVisible());
		verify(eventPublisher).publishEvent(any(NotificationCreatedEvent.class));
	}

	@Test
	void hidesDisabledGoalNotificationsFromTheEmployeeInbox() {
		SystemConfig disabled = new SystemConfig();
		disabled.setConfigKey("notification.goal_approval.enabled");
		disabled.setConfigValue("false");
		when(systemConfigRepository.findByConfigKey("notification.in_app.enabled")).thenReturn(Optional.empty());
		when(systemConfigRepository.findByConfigKey("notification.goal_approval.enabled"))
				.thenReturn(Optional.of(disabled));

		notificationService.createNotification(dto);

		assertFalse(notification.getInAppVisible());
		verify(eventPublisher).publishEvent(any(NotificationCreatedEvent.class));
	}

	@Test
	void keepsMandatoryRatingReleaseVisibleEvenWhenInAppNotificationsAreDisabled() {
		dto.setNotificationType("FINAL_RATING_RELEASED");
		notification.setNotificationType(dto.getNotificationType());
		SystemConfig disabled = new SystemConfig();
		disabled.setConfigKey("notification.in_app.enabled");
		disabled.setConfigValue("false");
		when(systemConfigRepository.findByConfigKey("notification.in_app.enabled"))
				.thenReturn(Optional.of(disabled));

		notificationService.createNotification(dto);

		assertTrue(notification.getInAppVisible());
	}
}
