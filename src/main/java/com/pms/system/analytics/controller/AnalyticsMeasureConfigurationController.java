package com.pms.system.analytics.controller;

import java.security.Principal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.analytics.service.AnalyticsMeasure;
import com.pms.system.analytics.service.AnalyticsMeasureConfigurationService;
import com.pms.system.analytics.service.AnalyticsMeasureConfigurationService.MeasureSettingUpdate;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/analytics/measures")
public class AnalyticsMeasureConfigurationController {

	private final AnalyticsMeasureConfigurationService configurationService;

	@GetMapping("/configuration")
	public String configuration(Principal principal, Model model) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
					"Sign in to configure analytics measures.");
		}
		model.addAttribute("measures", configurationService.settingsForManager(principal.getName()));
		return "analytics/measure-configuration";
	}

	@PostMapping("/configuration")
	public String save(@RequestParam Map<String, String> form, Principal principal,
			RedirectAttributes redirectAttributes) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
					"Sign in to configure analytics measures.");
		}
		List<MeasureSettingUpdate> updates = Arrays.stream(AnalyticsMeasure.values())
				.map(measure -> new MeasureSettingUpdate(measure.name(),
						form.get("label_" + measure.name()),
						form.containsKey("enabled_" + measure.name())))
				.toList();
		configurationService.save(principal.getName(), updates);
		redirectAttributes.addFlashAttribute("successMessage",
				"Approved analytics measures were updated.");
		return "redirect:/analytics/measures/configuration";
	}
}
