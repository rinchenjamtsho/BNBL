package com.pms.system.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.enums.NotificationDeliveryStatus;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Notification;
import com.pms.system.pms.entity.NotificationDelivery;
import com.pms.system.pms.repository.NotificationDeliveryRepository;
import com.pms.system.pms.repository.NotificationRepository;
import com.pms.system.pms.repository.SystemConfigRepository;

@ExtendWith(MockitoExtension.class)
class NotificationEmailDeliveryServiceTest {

	private static final Long NOTIFICATION_ID = 11L;
	private static final Long EMPLOYEE_ID = 22L;
	private static final Long DELIVERY_ID = 33L;
	private static final LocalDateTime BUSINESS_DAY = LocalDate.of(2026, 11, 18).atTime(10, 0);

	@Mock
	private NotificationDeliveryRepository deliveryRepository;
	@Mock
	private NotificationRepository notificationRepository;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private SystemConfigRepository systemConfigRepository;
	@Mock
	private ObjectProvider<JavaMailSender> mailSenderProvider;
	@Mock
	private JavaMailSender mailSender;
	@Mock
	private Environment environment;

	@InjectMocks
	private NotificationEmailDeliveryService deliveryService;

	private Notification notification;
	private Employee employee;
	private NotificationDelivery delivery;

	@BeforeEach
	void setUp() {
		notification = new Notification();
		notification.setId(NOTIFICATION_ID);
		notification.setEmployeeId(EMPLOYEE_ID);
		notification.setNotificationCode("NTF-EMAIL-TEST");
		notification.setNotificationType("APPRAISAL_DEADLINE");
		notification.setSubject("Appraisal deadline approaching");
		notification.setMessage("Complete the appraisal by 2026-11-20.");
		notification.setLink("/performance-reviews/all");
		notification.setPriority("HIGH");

		employee = new Employee();
		employee.setId(EMPLOYEE_ID);
		employee.setEmail("employee@bnb.bt");

	}

	@Test
	void sendsEmailAndPersistsSuccessfulDelivery() {
		prepareImmediateDelivery();

		deliveryService.enqueue(notification, BUSINESS_DAY);

		assertEquals(NotificationDeliveryStatus.SENT, delivery.getStatus());
		assertEquals(1, delivery.getAttemptCount());
		assertEquals(BUSINESS_DAY, delivery.getSentAt());
		ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(mail.capture());
		assertEquals("system_notification@bnb.bt", mail.getValue().getFrom());
		assertEquals("employee@bnb.bt", mail.getValue().getTo()[0]);
		assertTrue(mail.getValue().getText().contains("Complete the appraisal"));
		assertTrue(mail.getValue().getText().contains("/performance-reviews/all"));
	}

	@Test
	void recordsMailFailureAndSchedulesRetry() {
		prepareImmediateDelivery();
		doThrow(new MailSendException("SMTP unavailable")).when(mailSender).send(any(SimpleMailMessage.class));

		deliveryService.enqueue(notification, BUSINESS_DAY);

		assertEquals(NotificationDeliveryStatus.FAILED, delivery.getStatus());
		assertEquals(1, delivery.getAttemptCount());
		assertEquals("SMTP unavailable", delivery.getLastError());
		assertEquals(BUSINESS_DAY.plusMinutes(1), delivery.getNextAttemptAt());
	}

	@Test
	void defersNonUrgentDeliveryUntilQuietHoursEnd() {
		when(deliveryRepository.save(any(NotificationDelivery.class))).thenAnswer(invocation -> {
			delivery = invocation.getArgument(0);
			delivery.setId(DELIVERY_ID);
			return delivery;
		});

		deliveryService.enqueue(notification, LocalDate.of(2026, 11, 18).atTime(20, 0));

		assertEquals(NotificationDeliveryStatus.PENDING, delivery.getStatus());
		assertEquals(LocalDate.of(2026, 11, 19).atTime(9, 0), delivery.getNextAttemptAt());
		verify(mailSender, never()).send(any(SimpleMailMessage.class));
	}

	@Test
	void doesNotQueueEmailWhenTheNotificationCategoryIsDisabled() {
		com.pms.system.pms.entity.SystemConfig disabled = new com.pms.system.pms.entity.SystemConfig();
		disabled.setConfigKey("notification.appraisal_deadline.enabled");
		disabled.setConfigValue("false");
		when(systemConfigRepository.findByConfigKey("notification.email.enabled")).thenReturn(Optional.empty());
		when(systemConfigRepository.findByConfigKey("notification.appraisal_deadline.enabled"))
				.thenReturn(Optional.of(disabled));

		deliveryService.enqueue(notification, BUSINESS_DAY);

		verify(deliveryRepository, never()).save(any(NotificationDelivery.class));
	}

	@Test
	void releasedRatingEmailDoesNotIncludeTheConfidentialScore() {
		notification.setNotificationType("FINAL_RATING_RELEASED");
		notification.setMessage("Your rating is 1.75");
		prepareImmediateDelivery();

		deliveryService.enqueue(notification, BUSINESS_DAY);

		ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(mail.capture());
		assertFalse(mail.getValue().getText().contains("1.75"));
		assertTrue(mail.getValue().getText().contains("available in PMS"));
	}

	@Test
	void refusesManualRetryForPendingDelivery() {
		NotificationDelivery pending = new NotificationDelivery();
		pending.setId(DELIVERY_ID);
		pending.setNotificationId(NOTIFICATION_ID);
		pending.setStatus(NotificationDeliveryStatus.PENDING);
		when(deliveryRepository.findById(DELIVERY_ID)).thenReturn(Optional.of(pending));

		assertThrows(IllegalStateException.class, () -> deliveryService.retryDelivery(DELIVERY_ID));

		verify(notificationRepository, never()).findById(NOTIFICATION_ID);
		verify(mailSender, never()).send(any(SimpleMailMessage.class));
	}

	private void prepareImmediateDelivery() {
		when(deliveryRepository.findByNotificationIdAndChannel(NOTIFICATION_ID, "EMAIL"))
				.thenReturn(Optional.empty());
		when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);
		when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee));
		when(notificationRepository.findById(NOTIFICATION_ID)).thenReturn(Optional.of(notification));
		when(deliveryRepository.save(any(NotificationDelivery.class))).thenAnswer(invocation -> {
			delivery = invocation.getArgument(0);
			if (delivery.getId() == null) {
				delivery.setId(DELIVERY_ID);
			}
			return delivery;
		});
		when(deliveryRepository.claimForProcessing(eq(DELIVERY_ID), anyCollection(),
				eq(NotificationDeliveryStatus.PROCESSING), eq(BUSINESS_DAY))).thenAnswer(invocation -> {
					delivery.setStatus(NotificationDeliveryStatus.PROCESSING);
					return 1;
				});
		when(deliveryRepository.findById(DELIVERY_ID)).thenAnswer(invocation -> Optional.of(delivery));
	}
}
