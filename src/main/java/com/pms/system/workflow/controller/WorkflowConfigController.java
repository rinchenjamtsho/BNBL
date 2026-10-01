package com.pms.system.workflow.controller;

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
@RequestMapping("/workflow-config")
@RequiredArgsConstructor
@Slf4j
public class WorkflowConfigController {

	private final SystemConfigRepository systemConfigRepository;

	@GetMapping
	public String index() {
		return "redirect:/workflow-config/all";
	}

	@GetMapping("/all")
	public String workflowConfig(Model model) {
		log.info("Load workflow configuration");
		
		Map<String, String> settings = new HashMap<>();
		
		settings.put("goal_approval_required", getConfigValue("workflow.goal_approval.required", "true"));
		settings.put("goal_approval_levels", getConfigValue("workflow.goal_approval.levels", "1"));
		settings.put("feedback_request_enabled", getConfigValue("workflow.feedback_request.enabled", "true"));
		settings.put("self_assessment_required", getConfigValue("workflow.self_assessment.required", "true"));
		settings.put("manager_review_required", getConfigValue("workflow.manager_review.required", "true"));
		settings.put("calibration_enabled", getConfigValue("workflow.calibration.enabled", "false"));
		settings.put("auto_escalation_days", getConfigValue("workflow.auto_escalation.days", "7"));
		settings.put("reminder_frequency_days", getConfigValue("workflow.reminder.frequency.days", "3"));
		
		model.addAttribute("settings", settings);
		return "workflow/workflow-config-list";
	}

	@PostMapping
	public String saveSettings(
			@RequestParam(name = "goal_approval_required", required = false) Boolean goalApprovalRequired,
			@RequestParam(name = "goal_approval_levels") Integer goalApprovalLevels,
			@RequestParam(name = "feedback_request_enabled", required = false) Boolean feedbackRequestEnabled,
			@RequestParam(name = "self_assessment_required", required = false) Boolean selfAssessmentRequired,
			@RequestParam(name = "manager_review_required", required = false) Boolean managerReviewRequired,
			@RequestParam(name = "calibration_enabled", required = false) Boolean calibrationEnabled,
			@RequestParam(name = "auto_escalation_days") Integer autoEscalationDays,
			@RequestParam(name = "reminder_frequency_days") Integer reminderFrequencyDays,
			RedirectAttributes redirectAttributes) {
		
		log.info("Save workflow configuration");
		
		saveConfigValue("workflow.goal_approval.required", goalApprovalRequired != null ? goalApprovalRequired.toString() : "false");
		saveConfigValue("workflow.goal_approval.levels", goalApprovalLevels.toString());
		saveConfigValue("workflow.feedback_request.enabled", feedbackRequestEnabled != null ? feedbackRequestEnabled.toString() : "false");
		saveConfigValue("workflow.self_assessment.required", selfAssessmentRequired != null ? selfAssessmentRequired.toString() : "false");
		saveConfigValue("workflow.manager_review.required", managerReviewRequired != null ? managerReviewRequired.toString() : "false");
		saveConfigValue("workflow.calibration.enabled", calibrationEnabled != null ? calibrationEnabled.toString() : "false");
		saveConfigValue("workflow.auto_escalation.days", autoEscalationDays.toString());
		saveConfigValue("workflow.reminder.frequency.days", reminderFrequencyDays.toString());
		
		redirectAttributes.addFlashAttribute("successMessage", "Workflow configuration saved successfully!");
		return "redirect:/workflow-config/all";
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
					newConfig.setDescription("Workflow configuration");
					newConfig.setConfigType("WORKFLOW");
					systemConfigRepository.save(newConfig);
				}
		);
	}
}
