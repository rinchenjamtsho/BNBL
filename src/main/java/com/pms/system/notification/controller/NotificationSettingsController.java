package com.pms.system.notification.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.pms.repository.SystemConfigRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/notifications/settings")
@RequiredArgsConstructor
@Slf4j
public class NotificationSettingsController {

	private final SystemConfigRepository systemConfigRepository;

	@GetMapping
	public String settings(Model model) {
		log.info("Load notification settings");
		
		// Load notification settings from system config
		Map<String, String> settings = new HashMap<>();
		
		settings.put("email_enabled", getConfigValue("notification.email.enabled", "false"));
		settings.put("in_app_enabled", getConfigValue("notification.in_app.enabled", "true"));
		settings.put("goal_approval", getConfigValue("notification.goal_approval.enabled", "true"));
		settings.put("feedback_request", getConfigValue("notification.feedback_request.enabled", "true"));
		settings.put("appraisal_deadline", getConfigValue("notification.appraisal_deadline.enabled", "true"));
		settings.put("check_in_reminder", getConfigValue("notification.check_in_reminder.enabled", "true"));
		settings.put("quiet_hours_start", getConfigValue("notification.quiet_hours.start", "18:00"));
		settings.put("quiet_hours_end", getConfigValue("notification.quiet_hours.end", "09:00"));
		settings.put("digest_frequency", getConfigValue("notification.digest.frequency", "immediate"));
		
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
			RedirectAttributes redirectAttributes) {
		
		log.info("Save notification settings");
		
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
		
		redirectAttributes.addFlashAttribute("successMessage", "Notification settings saved successfully!");
		return "redirect:/notifications/settings";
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
