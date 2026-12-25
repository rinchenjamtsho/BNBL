package com.pms.system.integration.service;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import com.pms.system.integration.dto.ErpEmployeeEvent;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class ErpEmployeeSyncAlertService {

	private final ObjectProvider<JavaMailSender> mailSenderProvider;
	private final Environment environment;

	public void notifyFailure(ErpEmployeeEvent event, int acknowledgmentStatus, String reason) {
		String recipients = environment.getProperty("pms.erpnext.support-email", "").trim();
		if (recipients.isBlank()) {
			log.error("ERP employee event {} failed with HTTP {} but no support email is configured.",
					eventId(event), acknowledgmentStatus);
			return;
		}

		List<String> addresses = Arrays.stream(recipients.split("[,;]"))
				.map(String::trim).filter(address -> !address.isBlank()).toList();
		if (addresses.isEmpty()) {
			log.error("ERP employee event {} failed but no valid support email recipients are configured.",
					eventId(event));
			return;
		}
		String from = Optional.ofNullable(environment.getProperty("notification.email.from"))
				.filter(value -> !value.isBlank())
				.orElseGet(() -> environment.getProperty("app.mail.from", "").trim());
		if (from.isBlank()) {
			log.error("ERP employee event {} failed but no notification sender is configured.", eventId(event));
			return;
		}

		try {
			validateAddress(from);
			for (String address : addresses) {
				validateAddress(address);
			}
		} catch (AddressException e) {
			log.error("ERP employee event {} failed but the configured support email address is invalid.",
					eventId(event), e);
			return;
		}

		JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
		if (mailSender == null) {
			log.error("ERP employee event {} failed but no SMTP sender is configured.", eventId(event));
			return;
		}

		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(addresses.toArray(String[]::new));
		message.setSubject("PMS ERP employee synchronization failed");
		message.setText("An ERP employee event could not be processed.\n"
				+ "Event ID: " + eventId(event) + "\n"
				+ "Acknowledgment status: " + acknowledgmentStatus + "\n"
				+ "Failure: " + Optional.ofNullable(reason).orElse("Unspecified processing failure.") + "\n"
				+ "After correcting the issue, resend the same event ID and payload from ERPNext.");
		try {
			mailSender.send(message);
		} catch (MailException e) {
			log.error("Unable to send ERP employee synchronization failure alert for event {}.", eventId(event), e);
		}
	}

	private String eventId(ErpEmployeeEvent event) {
		return event == null || event.eventId() == null || event.eventId().isBlank()
				? "unknown" : event.eventId().trim();
	}

	private void validateAddress(String address) throws AddressException {
		InternetAddress parsed = new InternetAddress(address, true);
		parsed.validate();
	}
}
