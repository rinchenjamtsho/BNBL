package com.pms.system.feedbackrequest.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.performanceplan.service.PerformancePlanService;
import com.pms.system.performancereview.service.PerformanceReviewService;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.dto.PerformancePlanDTO;
import com.pms.system.pms.dto.PerformanceReviewDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/feedback-requests")
public class FeedbackRequestController {

	private final FeedbackRequestService feedbackRequestService;
	private final GoalSheetService goalSheetService;
	private final PerformancePlanService performancePlanService;
	private final PerformanceReviewService performanceReviewService;

	private static String DISPLAY_REQUEST_FORM = "feedbackrequest/feedback-request-form";
	private static String DISPLAY_REQUEST_LIST = "feedbackrequest/feedback-request-list";

	@GetMapping
	public String index() {
		return "redirect:/feedback-requests/all";
	}

	@GetMapping("/form")
	public String showFeedbackRequestForm(Model model) {
		log.info("Get the feedback request form");
		List<GoalSheetDTO> goalSheets = goalSheetService.getAllGoalSheets();
		List<PerformancePlanDTO> performancePlans = performancePlanService.getAllPerformancePlans();
		List<PerformanceReviewDTO> performanceReviews = performanceReviewService.getAllPerformanceReviews();
		FeedbackRequestDTO request = new FeedbackRequestDTO();
		model.addAttribute("goalSheets", goalSheets);
		model.addAttribute("performancePlans", performancePlans);
		model.addAttribute("performanceReviews", performanceReviews);
		model.addAttribute("request", request);
		return DISPLAY_REQUEST_FORM;
	}

	@PostMapping("/save")
	public String saveFeedbackRequest(@Valid @ModelAttribute("request") FeedbackRequestDTO requestDTO, BindingResult result,
			RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			log.info("error happened");
			List<GoalSheetDTO> goalSheets = goalSheetService.getAllGoalSheets();
			List<PerformancePlanDTO> performancePlans = performancePlanService.getAllPerformancePlans();
			List<PerformanceReviewDTO> performanceReviews = performanceReviewService.getAllPerformanceReviews();
			redirectAttributes.addFlashAttribute("goalSheets", goalSheets);
			redirectAttributes.addFlashAttribute("performancePlans", performancePlans);
			redirectAttributes.addFlashAttribute("performanceReviews", performanceReviews);
			redirectAttributes.addFlashAttribute("error", "There was some error encountered, try again!.");
			return DISPLAY_REQUEST_FORM;
		}

		if (requestDTO.getId() == null) {
			feedbackRequestService.createFeedbackRequest(requestDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Feedback request created successfully.");
		} else {
			feedbackRequestService.updateFeedbackRequest(requestDTO.getId(), requestDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Feedback request updated successfully.");
		}

		return "redirect:/feedback-requests/all";
	}

	@GetMapping("/all")
	public String showAllFeedbackRequests(Model model) {
		log.info("Show all feedback requests");
		List<FeedbackRequestDTO> requests = feedbackRequestService.getAllFeedbackRequests();
		List<GoalSheetDTO> goalSheets = goalSheetService.getAllGoalSheets();
		List<PerformancePlanDTO> performancePlans = performancePlanService.getAllPerformancePlans();
		List<PerformanceReviewDTO> performanceReviews = performanceReviewService.getAllPerformanceReviews();
		model.addAttribute("requests", requests);
		model.addAttribute("goalSheets", goalSheets);
		model.addAttribute("performancePlans", performancePlans);
		model.addAttribute("performanceReviews", performanceReviews);
		model.addAttribute("request", new FeedbackRequestDTO());
		return DISPLAY_REQUEST_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editFeedbackRequest(@PathVariable Long id, Model model) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(id);
		List<GoalSheetDTO> goalSheets = goalSheetService.getAllGoalSheets();
		List<PerformancePlanDTO> performancePlans = performancePlanService.getAllPerformancePlans();
		List<PerformanceReviewDTO> performanceReviews = performanceReviewService.getAllPerformanceReviews();
		model.addAttribute("goalSheets", goalSheets);
		model.addAttribute("performancePlans", performancePlans);
		model.addAttribute("performanceReviews", performanceReviews);
		model.addAttribute("request", request);
		return DISPLAY_REQUEST_FORM;
	}

	@GetMapping("/code/{requestCode}")
	public ResponseEntity<FeedbackRequestDTO> getFeedbackRequestByCode(@PathVariable String requestCode) {
		return ResponseEntity.ok(feedbackRequestService.getFeedbackRequestByCode(requestCode));
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByEmployeeId(@PathVariable Long employeeId) {
		return ResponseEntity.ok(feedbackRequestService.getByEmployeeId(employeeId));
	}

	@GetMapping("/type/{feedbackType}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByFeedbackType(@PathVariable String feedbackType) {
		return ResponseEntity.ok(feedbackRequestService.getByFeedbackType(feedbackType));
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByStatus(@PathVariable String status) {
		return ResponseEntity.ok(feedbackRequestService.getByStatus(status));
	}

	@PutMapping("/{id}")
	public ResponseEntity<FeedbackRequestDTO> updateFeedbackRequest(@PathVariable Long id,
			@RequestBody FeedbackRequestDTO dto) {
		log.info("Request to update feedback request ID: {}", id);
		return ResponseEntity.ok(feedbackRequestService.updateFeedbackRequest(id, dto));
	}

	@PatchMapping("/{id}/status")
	public ResponseEntity<Void> updateStatus(@PathVariable Long id, @RequestParam String status) {
		log.info("Request to update feedback request status ID: {}", id);
		feedbackRequestService.updateStatus(id, status);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteFeedbackRequest(@PathVariable Long id) {
		log.info("Request to delete feedback request ID: {}", id);
		feedbackRequestService.deleteFeedbackRequest(id);
		return ResponseEntity.noContent().build();
	}
}
