package com.pms.system.performanceplan.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.performancecycle.service.PerformanceCycleService;
import com.pms.system.performanceplan.service.PerformancePlanService;
import com.pms.system.pms.dto.PerformanceCycleDTO;
import com.pms.system.pms.dto.PerformancePlanDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/performance-plans")
@RequiredArgsConstructor
@Slf4j
public class PerformancePlanController {

	private final PerformancePlanService performancePlanService;
	private final PerformanceCycleService performanceCycleService;

	private static String DISPLAY_PLAN_LIST = "performanceplan/performance-plan-list";
	private static String DISPLAY_PLAN_FORM = "performanceplan/performance-plan-form";

	@GetMapping
	public String index() {
		return "redirect:/performance-plans/all";
	}

	@GetMapping("/all")
	public String showAllPerformancePlans(Model model) {
		log.info("Show all performance plans");
		List<PerformancePlanDTO> plans = performancePlanService.getAllPerformancePlans();
		List<PerformanceCycleDTO> cycles = performanceCycleService.getAllPerformanceCycles();
		model.addAttribute("plans", plans);
		model.addAttribute("cycles", cycles);
		model.addAttribute("plan", new PerformancePlanDTO());
		return DISPLAY_PLAN_LIST;
	}

	@GetMapping("/form")
	public String showForm(Model model) {
		List<PerformanceCycleDTO> cycles = performanceCycleService.getAllPerformanceCycles();
		model.addAttribute("cycles", cycles);
		model.addAttribute("plan", new PerformancePlanDTO());
		return DISPLAY_PLAN_FORM;
	}

	@PostMapping("/save")
	public String save(@ModelAttribute PerformancePlanDTO plan, RedirectAttributes redirectAttributes) {
		log.info("Save performance plan: {}", plan.getPlanTitle());
		performancePlanService.createPerformancePlan(plan);
		redirectAttributes.addFlashAttribute("successMessage", "Performance plan saved successfully!");
		return "redirect:/performance-plans/all";
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model) {
		PerformancePlanDTO plan = performancePlanService.getPerformancePlanById(id);
		List<PerformanceCycleDTO> cycles = performanceCycleService.getAllPerformanceCycles();
		model.addAttribute("plan", plan);
		model.addAttribute("cycles", cycles);
		return DISPLAY_PLAN_FORM;
	}

	@GetMapping("/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		log.info("Delete performance plan: {}", id);
		performancePlanService.deletePerformancePlan(id);
		redirectAttributes.addFlashAttribute("successMessage", "Performance plan deleted successfully!");
		return "redirect:/performance-plans/all";
	}
}
