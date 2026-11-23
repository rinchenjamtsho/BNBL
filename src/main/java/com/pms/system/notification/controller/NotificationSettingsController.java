package com.pms.system.notification.controller;

import java.net.URI;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.pms.repository.SystemConfigRepository;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/notifications/settings")
@RequiredArgsConstructor
@Slf4j
public class NotificationSettingsController {

	private final SystemConfigRepository systemConfigRepository;
	private final Environment environment;

	@GetMapping
	public String settings(Model model) {
		log.info("Load notification settings");
		
		// Load notification settings from system config
		Map<String, String> settings = new HashMap<>();
		
		settings.put("email_enabled", getConfigValue("notification.email.enabled", "true"));
		settings.put("in_app_enabled", getConfigValue("notification.in_app.enabled", "true"));
		settings.put("goal_approval", getConfigValue("notification.goal_approval.enabled", "true"));
		settings.put("feedback_request", getConfigValue("notification.feedback_request.enabled", "true"));
		settings.put("appraisal_deadline", getConfigValue("notification.appraisal_deadline.enabled", "true"));
		settings.put("check_in_reminder", getConfigValue("notification.check_in_reminder.enabled", "true"));
		settings.put("quiet_hours_start", getConfigValue("notification.quiet_hours.start", "18:00"));
		settings.put("quiet_hours_end", getConfigValue("notification.quiet_hours.end", "09:00"));
		settings.put("digest_frequency", getConfigValue("notification.digest.frequency", "immediate"));
		settings.put("reminder_days", getConfigValue("notification.reminder.days", "3"));
		settings.put("escalation_levels", getConfigValue("notification.escalation.levels", "1"));
		settings.put("email_from", getConfigValue("notification.email.from",
				environment.getProperty("app.mail.from", environment.getProperty("SES_FROM_ADDRESS",
						"system_notification@bnb.bt"))));
		settings.put("email_base_url", getConfigValue("notification.email.base-url",
				environment.getProperty("app.base-url", "")));
		settings.put("email_subject_template",
				getConfigValue("notification.email.subject.template", "{subject}"));
		settings.put("email_body_template",
				getConfigValue("notification.email.body.template", "{message}\n\nOpen: {link}"));
		
		model.addAttribute("settings", settings);
		return "notification/notification-settings";
	}

	@PostMapping
	public String saveSettings(
			@RequestParam(name = "email_enabled", required = false) Boolean emailEnabled,
			@RequestParam(name = "in_app_enabled", required = false) Boolean inAppEnabled,
			@RequestParam(name = "goal_approval", required = false) Boolean goalApproval,
			@RequestParam(name = "feedback_request", required = false) Boolean feedbackRequest,
			@RequestParam(name = "appraisal_deadline", required = false) Boolean appraisalDeadline,
			@RequestParam(name = "check_in_reminder", required = false) Boolean checkInReminder,
			@RequestParam(name = "quiet_hours_start") String quietHoursStart,
			@RequestParam(name = "quiet_hours_end") String quietHoursEnd,
			@RequestParam(name = "digest_frequency") String digestFrequency,
			@RequestParam(name = "reminder_days") Integer reminderDays,
			@RequestParam(name = "escalation_levels") Integer escalationLevels,
			@RequestParam(name = "email_from") String emailFrom,
			@RequestParam(name = "email_base_url", required = false) String emailBaseUrl,
			@RequestParam(name = "email_subject_template") String emailSubjectTemplate,
			@RequestParam(name = "email_body_template") String emailBodyTemplate,
			RedirectAttributes redirectAttributes) {
		
		log.info("Save notification settings");
		if (reminderDays == null || reminderDays < 1 || reminderDays > 30) {
			redirectAttributes.addFlashAttribute("errorMessage", "Reminder interval must be between 1 and 30 days.");
			return "redirect:/notifications/settings";
		}
		if (escalationLevels == null || escalationLevels < 1 || escalationLevels > 3) {
			redirectAttributes.addFlashAttribute("errorMessage", "Escalation levels must be between 1 and 3.");
			return "redirect:/notifications/settings";
		}
		if (!isValidTime(quietHoursStart) || !isValidTime(quietHoursEnd)) {
			redirectAttributes.addFlashAttribute("errorMessage", "Quiet hours must use valid 24-hour times.");
			return "redirect:/notifications/settings";
		}
		if (!isValidEmail(emailFrom)) {
			redirectAttributes.addFlashAttribute("errorMessage", "Enter a valid notification sender email address.");
			return "redirect:/notifications/settings";
		}
		if (!isValidBaseUrl(emailBaseUrl)) {
			redirectAttributes.addFlashAttribute("errorMessage",
					"Email base URL must be an absolute HTTP or HTTPS address without credentials.");
			return "redirect:/notifications/settings";
		}
		if (emailSubjectTemplate == null || emailSubjectTemplate.isBlank() || emailSubjectTemplate.length() > 200
				|| emailBodyTemplate == null || emailBodyTemplate.isBlank() || emailBodyTemplate.length() > 4000) {
			redirectAttributes.addFlashAttribute("errorMessage",
					"Email templates must include content and stay within the allowed length.");
			return "redirect:/notifications/settings";
		}
		if (!"immediate".equals(digestFrequency) && !"daily".equals(digestFrequency)
				&& !"weekly".equals(digestFrequency) && !"never".equals(digestFrequency)) {
			redirectAttributes.addFlashAttribute("errorMessage", "Select a supported email digest frequency.");
			return "redirect:/notifications/settings";
		}
		
		// Save settings to system config
		saveConfigValue("notification.email.enabled", emailEnabled != null ? emailEnabled.toString() : "false");
		saveConfigValue("notification.in_app.enabled", inAppEnabled != null ? inAppEnabled.toString() : "false");
		saveConfigValue("notification.goal_approval.enabled", goalApproval != null ? goalApproval.toString() : "false");
		saveConfigValue("notification.feedback_request.enabled", feedbackRequest != null ? feedbackRequest.toString() : "false");
		saveConfigValue("notification.appraisal_deadline.enabled", appraisalDeadline != null ? appraisalDeadline.toString() : "false");
		saveConfigValue("notification.check_in_reminder.enabled", checkInReminder != null ? checkInReminder.toString() : "false");
		saveConfigValue("notification.quiet_hours.start", quietHoursStart);
		saveConfigValue("notification.quiet_hours.end", quietHoursEnd);
		saveConfigValue("notification.digest.frequency", digestFrequency);
		saveConfigValue("notification.reminder.days", reminderDays.toString());
		saveConfigValue("notification.escalation.levels", escalationLevels.toString());
		saveConfigValue("notification.email.from", emailFrom.trim());
		saveConfigValue("notification.email.base-url", emailBaseUrl == null ? "" : emailBaseUrl.trim());
		saveConfigValue("notification.email.subject.template", emailSubjectTemplate);
		saveConfigValue("notification.email.body.template", emailBodyTemplate);
		
		redirectAttributes.addFlashAttribute("successMessage", "Notification settings saved successfully!");
		return "redirect:/notifications/settings";
	}

	private boolean isValidTime(String value) {
		try {
			LocalTime.parse(value);
			return true;
		} catch (DateTimeParseException | NullPointerException e) {
			return false;
		}
	}

	private boolean isValidEmail(String value) {
		if (value == null || value.isBlank()) {
			return false;
		}
		try {
			InternetAddress address = new InternetAddress(value.trim(), true);
			address.validate();
			return true;
		} catch (AddressException e) {
			return false;
		}
	}

	private boolean isValidBaseUrl(String value) {
		if (value == null || value.isBlank()) {
			return true;
		}
		try {
			URI uri = URI.create(value.trim());
			return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
					&& uri.getHost() != null && uri.getUserInfo() == null && uri.getQuery() == null
					&& uri.getFragment() == null;
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	private String getConfigValue(String key, String defaultValue) {
		return systemConfigRepository.findByConfigKey(key)
				.map(config -> config.getConfigValue())
				.orElse(defaultValue);
	}

	private void saveConfigValue(String key, String value) {
		systemConfigRepository.findByConfigKey(key).ifPresentOrElse(
				config -> {
					config.setConfigValue(value);
					systemConfigRepository.save(config);
				},
				() -> {
					com.pms.system.pms.entity.SystemConfig newConfig = new com.pms.system.pms.entity.SystemConfig();
					newConfig.setConfigKey(key);
					newConfig.setConfigValue(value);
					newConfig.setDescription("Notification setting");
					newConfig.setConfigType("NOTIFICATION");
					systemConfigRepository.save(newConfig);
				}
		);
	}
}
