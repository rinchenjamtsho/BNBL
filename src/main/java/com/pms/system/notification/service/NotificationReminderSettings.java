package com.pms.system.notification.service;

import org.springframework.stereotype.Service;

import com.pms.system.pms.repository.SystemConfigRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NotificationReminderSettings {

	private static final int DEFAULT_REMINDER_DAYS = 3;
	private static final int MAX_REMINDER_DAYS = 30;

	private final SystemConfigRepository systemConfigRepository;

	public int getReminderDays() {
		String configuredDays = systemConfigRepository.findByConfigKey("notification.reminder.days")
				.map(config -> config.getConfigValue()).orElse(Integer.toString(DEFAULT_REMINDER_DAYS));
		try {
			int reminderDays = Integer.parseInt(configuredDays);
			if (reminderDays < 1 || reminderDays > MAX_REMINDER_DAYS) {
				throw new IllegalStateException("Notification reminder days must be between 1 and 30.");
			}
			return reminderDays;
		} catch (NumberFormatException e) {
			throw new IllegalStateException("Notification reminder days must be a whole number between 1 and 30.", e);
		}
	}

	public int getEscalationLevels() {
		String configuredLevels = systemConfigRepository.findByConfigKey("notification.escalation.levels")
				.map(config -> config.getConfigValue()).orElse("1");
		try {
			int escalationLevels = Integer.parseInt(configuredLevels);
			if (escalationLevels < 1 || escalationLevels > 3) {
				throw new IllegalStateException("Notification escalation levels must be between 1 and 3.");
			}
			return escalationLevels;
		} catch (NumberFormatException e) {
			throw new IllegalStateException("Notification escalation levels must be a whole number between 1 and 3.", e);
		}
	}
}
