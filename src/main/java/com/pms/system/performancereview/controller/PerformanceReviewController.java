package com.pms.system.performancereview.controller;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.appraisal.service.AppraisalTemplateService;
import com.pms.system.performancereview.service.PerformanceReviewService;
import com.pms.system.performanceplan.service.PerformancePlanService;
import com.pms.system.pms.dto.AppraisalTemplateDTO;
import com.pms.system.pms.dto.PerformancePlanDTO;
import com.pms.system.pms.dto.PerformanceReviewDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/performance-reviews")
@RequiredArgsConstructor
@Slf4j
public class PerformanceReviewController {

	private final PerformanceReviewService performanceReviewService;
	private final PerformancePlanService performancePlanService;
	private final AppraisalTemplateService appraisalTemplateService;

	private static String DISPLAY_REVIEW_LIST = "performancereview/performance-review-list";
	private static String DISPLAY_REVIEW_FORM = "performancereview/performance-review-form";

	@GetMapping
	public String index() {
		return "redirect:/performance-reviews/all";
	}

	@GetMapping("/all")
	public String showAllPerformanceReviews(Model model) {
		log.info("Show all performance reviews");
		List<PerformanceReviewDTO> reviews = performanceReviewService.getAllPerformanceReviews();
		List<PerformancePlanDTO> plans = performancePlanService.getAllPerformancePlans();
		model.addAttribute("reviews", reviews);
		model.addAttribute("plans", plans);
		model.addAttribute("review", new PerformanceReviewDTO());
		return DISPLAY_REVIEW_LIST;
	}

	@GetMapping("/form")
	public String showForm(Model model) {
		List<PerformancePlanDTO> plans = performancePlanService.getAllPerformancePlans();
		model.addAttribute("plans", plans);
		model.addAttribute("review", new PerformanceReviewDTO());
		return DISPLAY_REVIEW_FORM;
	}

	@PostMapping("/save")
	public String save(@ModelAttribute PerformanceReviewDTO review, RedirectAttributes redirectAttributes) {
		log.info("Save performance review");
		try {
			if (review.getId() == null) {
				performanceReviewService.createPerformanceReview(review);
			} else {
				performanceReviewService.updatePerformanceReview(review.getId(), review);
			}
			redirectAttributes.addFlashAttribute("successMessage", "Performance review saved successfully!");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		} catch (DataIntegrityViolationException e) {
			log.warn("Duplicate performance review rejected for plan {} and type {}", review.getPerformancePlanId(),
					review.getReviewType());
			redirectAttributes.addFlashAttribute("error",
					"A review of this type already exists for the selected performance plan.");
		}
		return "redirect:/performance-reviews/all";
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model) {
		PerformanceReviewDTO review = performanceReviewService.getPerformanceReviewById(id);
		List<PerformancePlanDTO> plans = performancePlanService.getAllPerformancePlans();
		model.addAttribute("review", review);
		model.addAttribute("plans", plans);
		return DISPLAY_REVIEW_FORM;
	}

	@GetMapping("/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		log.info("Delete performance review: {}", id);
		performanceReviewService.deletePerformanceReview(id);
		redirectAttributes.addFlashAttribute("successMessage", "Performance review deleted successfully!");
		return "redirect:/performance-reviews/all";
	}
}
