package com.pms.system.feedback.controller;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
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
import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.FeedbackDTO;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/feedback")
@Slf4j
public class FeedbackController {

	private final FeedbackService feedbackService;
	private final UserRepository userRepository;
	private final EmployeeRepository employeeRepository;
	private final FeedbackRequestService feedbackRequestService;
	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackRequestReviewerRepository reviewerRepository;
	private final FeedbackRepository feedbackRepository;

	private static String DISPLAY_FEEDBACK_FORM = "feedback/feedback-form";
	private static String DISPLAY_FEEDBACK_LIST = "feedback/feedback-list";

	@GetMapping
	public String index() {
		return "redirect:/feedback/all";
	}

	@GetMapping("/my")
	public String myFeedback(Model model, Principal principal) {
		log.info("Show my 360 feedback");
		if (principal == null) {
			return "redirect:/user/login";
		}

		User user = userRepository.findByUsername(principal.getName()).orElse(null);
		if (user == null || user.getEmailAddress() == null || user.getEmailAddress().isBlank()) {
			model.addAttribute("feedbackList", List.of());
			model.addAttribute("privacyError", "Your user account is not linked to an employee email address.");
			return "feedback/my-feedback";
		}

		var employee = employeeRepository.findByEmailIgnoreCase(user.getEmailAddress().trim()).orElse(null);
		if (employee == null) {
			model.addAttribute("feedbackList", List.of());
			model.addAttribute("privacyError", "No employee profile matches your account email address.");
			return "feedback/my-feedback";
		}

		List<FeedbackDTO> feedbackList = feedbackService.getByEmployeeId(employee.getId());
		feedbackList.stream().filter(feedback -> Boolean.TRUE.equals(feedback.getIsAnonymous())).forEach(feedback -> {
			feedback.setReviewerId(null);
			feedback.setReviewerName(null);
		});
		model.addAttribute("feedbackList", feedbackList);
		List<FeedbackRequestDTO> assignedRequests = reviewerRepository.findByReviewerId(employee.getId()).stream()
				.map(assignment -> feedbackRequestService.getFeedbackRequestById(assignment.getFeedbackRequest().getId()))
				.filter(request -> "PENDING".equalsIgnoreCase(request.getStatus()))
				.filter(request -> request.getDeadline() == null || !java.time.LocalDateTime.parse(request.getDeadline())
						.isBefore(java.time.LocalDateTime.now()))
				.filter(request -> !feedbackRepository.existsByFeedbackRequestIdAndReviewerId(request.getId(), employee.getId()))
				.toList();
		model.addAttribute("assignedRequests", assignedRequests);
		return "feedback/my-feedback";
	}

	@GetMapping("/request/{requestId}")
	public String respondToRequest(@PathVariable Long requestId, Model model, Principal principal) {
		Employee employee = getCurrentEmployee(principal);
		if (!reviewerRepository.existsByFeedbackRequestIdAndReviewerId(requestId, employee.getId())) {
			throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,
					"Only an assigned reviewer can respond to this request.");
		}
		var request = feedbackRequestRepository.findById(requestId)
				.orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
						org.springframework.http.HttpStatus.NOT_FOUND, "Feedback request not found."));
		if (!"PENDING".equalsIgnoreCase(request.getStatus())
				|| (request.getDeadline() != null && request.getDeadline().isBefore(java.time.LocalDateTime.now()))
				|| feedbackRepository.existsByFeedbackRequestIdAndReviewerId(requestId, employee.getId())) {
			throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
					"This feedback request is closed or already completed.");
		}
		FeedbackDTO feedback = new FeedbackDTO();
		feedback.setFeedbackCode("FB" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		feedback.setEmployeeId(request.getEmployeeId());
		feedback.setReviewerId(employee.getId());
		feedback.setFeedbackRequestId(requestId);
		feedback.setFeedbackSource("360".equalsIgnoreCase(request.getFeedbackType()) ? "360" : request.getFeedbackType());
		feedback.setIsAnonymous("360".equalsIgnoreCase(request.getFeedbackType()));
		model.addAttribute("feedback", feedback);
		model.addAttribute("isAssignedResponse", true);
		model.addAttribute("canSelectReviewer", false);
		model.addAttribute("currentReviewerName", employee.getEmployeeName());
		return DISPLAY_FEEDBACK_FORM;
	}

	@GetMapping("/form")
	public String showFeedbackForm(Model model, Principal principal) {
		log.info("Get the feedback form");
		FeedbackDTO feedback = new FeedbackDTO();
		model.addAttribute("feedback", feedback);
		prepareFeedbackFormModel(model, principal, feedback);
		return DISPLAY_FEEDBACK_FORM;
	}

	@PostMapping("/save")
	public String saveFeedback(@Valid @ModelAttribute("feedback") FeedbackDTO feedbackDTO, BindingResult result,
			Model model, RedirectAttributes redirectAttributes, Principal principal) {

		if (result.hasErrors()) {
			model.addAttribute("isAssignedResponse", feedbackDTO.getFeedbackRequestId() != null);
			prepareFeedbackFormModel(model, principal, feedbackDTO);
			model.addAttribute("error", "Please correct the feedback fields and submit again.");
			return DISPLAY_FEEDBACK_FORM;
		}

		try {
			if (feedbackDTO.getFeedbackRequestId() != null) {
				Employee employee = getCurrentEmployee(principal);
				feedbackDTO.setReviewerId(employee.getId());
				var request = feedbackRequestRepository.findById(feedbackDTO.getFeedbackRequestId())
						.orElseThrow(() -> new IllegalArgumentException("Feedback request not found."));
				feedbackDTO.setEmployeeId(request.getEmployeeId());
				if ("360".equalsIgnoreCase(request.getFeedbackType())) {
					feedbackDTO.setFeedbackSource("360");
					feedbackDTO.setIsAnonymous(true);
				}
			} else if (isAdmin(principal)) {
				if (feedbackDTO.getReviewerId() == null
						|| !employeeRepository.existsById(feedbackDTO.getReviewerId())) {
					throw new IllegalArgumentException("Select a valid employee as the feedback reviewer.");
				}
			} else {
				feedbackDTO.setReviewerId(getCurrentEmployee(principal).getId());
			}
			if (feedbackDTO.getId() == null) {
				feedbackService.createFeedback(feedbackDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Feedback created successfully.");
			} else {
				feedbackService.updateFeedback(feedbackDTO.getId(), feedbackDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Feedback updated successfully.");
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
			model.addAttribute("isAssignedResponse", feedbackDTO.getFeedbackRequestId() != null);
			prepareFeedbackFormModel(model, principal, feedbackDTO);
			model.addAttribute("error", e.getMessage());
			return DISPLAY_FEEDBACK_FORM;
		}

		return feedbackDTO.getFeedbackRequestId() != null ? "redirect:/feedback/my" : "redirect:/feedback/all";
	}

	@GetMapping("/all")
	public String showAllFeedback(Model model, Authentication authentication) {
		log.info("Show all feedback");
		List<FeedbackDTO> feedbackList = feedbackService.getAllFeedback();
		model.addAttribute("feedbackList", feedbackList);
		model.addAttribute("canManageFeedback", authentication.getAuthorities().stream()
				.anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())));
		return DISPLAY_FEEDBACK_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editFeedback(@PathVariable Long id, Model model, Principal principal) {
		FeedbackDTO feedback = feedbackService.getFeedbackById(id);
		model.addAttribute("feedback", feedback);
		prepareFeedbackFormModel(model, principal, feedback);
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
	private Employee getCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED,
					"Sign in to respond to feedback.");
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
						org.springframework.http.HttpStatus.FORBIDDEN, "User account not found."));
		if (user.getEmailAddress() == null || user.getEmailAddress().isBlank()) {
			throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,
					"Your account is not linked to an employee profile.");
		}
		return employeeRepository.findByEmailIgnoreCase(user.getEmailAddress().trim())
				.orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
						org.springframework.http.HttpStatus.FORBIDDEN, "No employee profile matches your account."));
	}

	private void prepareFeedbackFormModel(Model model, Principal principal, FeedbackDTO feedback) {
		if (feedback.getFeedbackRequestId() != null) {
			Employee employee = getCurrentEmployee(principal);
			model.addAttribute("canSelectReviewer", false);
			model.addAttribute("currentReviewerName", employee.getEmployeeName());
			return;
		}
		if (isAdmin(principal)) {
			model.addAttribute("canSelectReviewer", true);
			model.addAttribute("employees", employeeRepository.findAll());
			return;
		}
		Employee employee = getCurrentEmployee(principal);
		feedback.setReviewerId(employee.getId());
		model.addAttribute("canSelectReviewer", false);
		model.addAttribute("currentReviewerName", employee.getEmployeeName());
	}

	private boolean isAdmin(Principal principal) {
		return principal != null && userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "APPROVER".equalsIgnoreCase(role) || "ROLE_APPROVER".equalsIgnoreCase(role));
	}
}
