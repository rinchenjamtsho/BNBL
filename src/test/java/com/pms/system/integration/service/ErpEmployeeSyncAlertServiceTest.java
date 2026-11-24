package com.pms.system.integration.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.pms.system.integration.dto.ErpEmployeeEvent;

@ExtendWith(MockitoExtension.class)
class ErpEmployeeSyncAlertServiceTest {

	@Mock
	private ObjectProvider<JavaMailSender> mailSenderProvider;
	@Mock
	private Environment environment;
	@Mock
	private JavaMailSender mailSender;

	@Test
	void sendsMinimalFailureDetailsToConfiguredSupportRecipients() {
		when(environment.getProperty("pms.erpnext.support-email", "")).thenReturn("support@example.invalid");
		when(environment.getProperty("notification.email.from")).thenReturn("pms@example.invalid");
		when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);
		ErpEmployeeSyncAlertService service = new ErpEmployeeSyncAlertService(mailSenderProvider, environment);

		service.notifyFailure(event(), 422, "Supervisor mapping is invalid.");

		org.mockito.ArgumentCaptor<SimpleMailMessage> messageCaptor =
				org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(messageCaptor.capture());
		assertEquals("support@example.invalid", messageCaptor.getValue().getTo()[0]);
		assertEquals("PMS ERP employee synchronization failed", messageCaptor.getValue().getSubject());
		assertEquals(true, messageCaptor.getValue().getText().contains("Event ID: evt-1"));
		assertEquals(true, messageCaptor.getValue().getText().contains("Acknowledgment status: 422"));
		assertEquals(true, messageCaptor.getValue().getText().contains("Supervisor mapping is invalid."));
		assertEquals(false, messageCaptor.getValue().getText().contains("Employee One"));
	}

	@Test
	void recordsMissingSupportEmailConfigurationWithoutAttemptingMail() {
		when(environment.getProperty("pms.erpnext.support-email", "")).thenReturn("");
		ErpEmployeeSyncAlertService service = new ErpEmployeeSyncAlertService(mailSenderProvider, environment);

		assertDoesNotThrow(() -> service.notifyFailure(event(), 422, "Invalid supervisor."));

		verify(mailSenderProvider, never()).getIfAvailable();
		verify(mailSender, never()).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
	}

	private ErpEmployeeEvent event() {
		return new ErpEmployeeEvent("evt-1", "UPDATE", LocalDateTime.parse("2026-01-02T00:00:00"),
				"E-1", "Employee One", "In Service", null, null, null, null, null, null, null, null,
				null, null, null, null, null, null, null, null, null, null, null);
	}
}
