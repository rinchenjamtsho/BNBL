package com.pms.system.feedback.controller;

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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.feedback.service.FeedbackService;
import com.pms.system.pms.dto.FeedbackDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/feedback")
@Slf4j
public class FeedbackController {

	private final FeedbackService feedbackService;

	private static String DISPLAY_FEEDBACK_FORM = "feedback/feedback-form";
	private static String DISPLAY_FEEDBACK_LIST = "feedback/feedback-list";

	@GetMapping
	public String index() {
		return "redirect:/feedback/all";
	}

	@GetMapping("/my")
	public String myFeedback(Model model) {
		log.info("Show my 360 feedback");
		// TODO: Get current employee ID from session
		// For now, show all feedback
		List<FeedbackDTO> feedbackList = feedbackService.getAllFeedback();
		model.addAttribute("feedbackList", feedbackList);
		return "feedback/my-feedback";
	}

	@GetMapping("/form")
	public String showFeedbackForm(Model model) {
		log.info("Get the feedback form");
		FeedbackDTO feedback = new FeedbackDTO();
		model.addAttribute("feedback", feedback);
		return DISPLAY_FEEDBACK_FORM;
	}

	@PostMapping("/save")
	public String saveFeedback(@Valid @ModelAttribute("feedback") FeedbackDTO feedbackDTO, BindingResult result,
			RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			log.info("error happened");
			redirectAttributes.addFlashAttribute("error", "There was some error encountered, try again!.");
			return DISPLAY_FEEDBACK_FORM;
		}

		if (feedbackDTO.getId() == null) {
			feedbackService.createFeedback(feedbackDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Feedback created successfully.");
		} else {
			feedbackService.updateFeedback(feedbackDTO.getId(), feedbackDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Feedback updated successfully.");
		}

		return "redirect:/feedback/form";
	}

	@GetMapping("/all")
	public String showAllFeedback(Model model) {
		log.info("Show all feedback");
		List<FeedbackDTO> feedbackList = feedbackService.getAllFeedback();
		model.addAttribute("feedbackList", feedbackList);
		return DISPLAY_FEEDBACK_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editFeedback(@PathVariable Long id, Model model) {
		FeedbackDTO feedback = feedbackService.getFeedbackById(id);
		model.addAttribute("feedback", feedback);
		return DISPLAY_FEEDBACK_FORM;
	}

	@GetMapping("/code/{feedbackCode}")
	public ResponseEntity<FeedbackDTO> getFeedbackByCode(@PathVariable String feedbackCode) {
		return ResponseEntity.ok(feedbackService.getFeedbackByCode(feedbackCode));
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<FeedbackDTO>> getByEmployeeId(@PathVariable Long employeeId) {
		return ResponseEntity.ok(feedbackService.getByEmployeeId(employeeId));
	}

	@GetMapping("/reviewer/{reviewerId}")
	public ResponseEntity<List<FeedbackDTO>> getByReviewerId(@PathVariable Long reviewerId) {
		return ResponseEntity.ok(feedbackService.getByReviewerId(reviewerId));
	}

	@GetMapping("/goal-sheet/{goalSheetId}")
	public ResponseEntity<List<FeedbackDTO>> getByGoalSheetId(@PathVariable Long goalSheetId) {
		return ResponseEntity.ok(feedbackService.getByGoalSheetId(goalSheetId));
	}

	@GetMapping("/goal/{goalId}")
	public ResponseEntity<List<FeedbackDTO>> getByGoalId(@PathVariable Long goalId) {
		return ResponseEntity.ok(feedbackService.getByGoalId(goalId));
	}

	@GetMapping("/type/{feedbackType}")
	public ResponseEntity<List<FeedbackDTO>> getByFeedbackType(@PathVariable String feedbackType) {
		return ResponseEntity.ok(feedbackService.getByFeedbackType(feedbackType));
	}

	@GetMapping("/source/{feedbackSource}")
	public ResponseEntity<List<FeedbackDTO>> getByFeedbackSource(@PathVariable String feedbackSource) {
		return ResponseEntity.ok(feedbackService.getByFeedbackSource(feedbackSource));
	}

	@GetMapping("/unacknowledged/{employeeId}")
	public ResponseEntity<List<FeedbackDTO>> getUnacknowledgedFeedback(@PathVariable Long employeeId) {
		return ResponseEntity.ok(feedbackService.getUnacknowledgedFeedback(employeeId));
	}

	@PutMapping("/{id}")
	public ResponseEntity<FeedbackDTO> updateFeedback(@PathVariable Long id, @RequestBody FeedbackDTO dto) {
		log.info("Request to update feedback ID: {}", id);
		return ResponseEntity.ok(feedbackService.updateFeedback(id, dto));
	}

	@PatchMapping("/{id}/acknowledge")
	public ResponseEntity<Void> acknowledgeFeedback(@PathVariable Long id) {
		log.info("Request to acknowledge feedback ID: {}", id);
		feedbackService.acknowledgeFeedback(id);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteFeedback(@PathVariable Long id) {
		log.info("Request to delete feedback ID: {}", id);
		feedbackService.deleteFeedback(id);
		return ResponseEntity.noContent().build();
	}
}
