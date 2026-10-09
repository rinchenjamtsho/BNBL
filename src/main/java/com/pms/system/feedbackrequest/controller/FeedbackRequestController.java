package com.pms.system.feedbackrequest.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.entity.Employee;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;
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
	private final EmployeeRepository employeeRepository;
	private final UserRepository userRepository;

	private static String DISPLAY_REQUEST_FORM = "feedbackrequest/feedback-request-form";
	private static String DISPLAY_REQUEST_LIST = "feedbackrequest/feedback-request-list";

	@GetMapping
	public String index() {
		return "redirect:/feedback-requests/all";
	}

	@GetMapping("/form")
	public String showFeedbackRequestForm(Model model, Principal principal) {
		log.info("Get the feedback request form");
		List<GoalSheetDTO> goalSheets = goalSheetService.getAllGoalSheets();
		List<PerformancePlanDTO> performancePlans = performancePlanService.getAllPerformancePlans();
		List<PerformanceReviewDTO> performanceReviews = performanceReviewService.getAllPerformanceReviews();
		FeedbackRequestDTO request = new FeedbackRequestDTO();
		if (!isAdmin(principal)) {
			request.setEmployeeId(getCurrentEmployee(principal).getId());
		}
		model.addAttribute("goalSheets", goalSheets);
		model.addAttribute("performancePlans", performancePlans);
		model.addAttribute("performanceReviews", performanceReviews);
		model.addAttribute("employees", employeeRepository.findAll());
		model.addAttribute("request", request);
		return DISPLAY_REQUEST_FORM;
	}

	@PostMapping("/save")
	public String saveFeedbackRequest(@Valid @ModelAttribute("request") FeedbackRequestDTO requestDTO, BindingResult result,
			Model model, RedirectAttributes redirectAttributes, Principal principal) {

		if (result.hasErrors()) {
			populateFormOptions(model);
			model.addAttribute("error", "Please correct the highlighted feedback request fields.");
			return DISPLAY_REQUEST_FORM;
		}

		try {
			requireCanRequestForEmployee(requestDTO.getEmployeeId(), principal);
			if ("360".equalsIgnoreCase(requestDTO.getFeedbackType())) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN,
						"360 evaluator assignments are managed by the annual HR assignment workflow.");
			}
			if (requestDTO.getId() != null) {
				FeedbackRequestDTO existing = feedbackRequestService.getFeedbackRequestById(requestDTO.getId());
				requireCanRequestForEmployee(existing.getEmployeeId(), principal);
			}
			if (requestDTO.getId() == null) {
				feedbackRequestService.createFeedbackRequest(requestDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Feedback request created successfully.");
			} else {
				feedbackRequestService.updateFeedbackRequest(requestDTO.getId(), requestDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Feedback request updated successfully.");
			}
		} catch (IllegalArgumentException e) {
			populateFormOptions(model);
			model.addAttribute("error", e.getMessage());
			return DISPLAY_REQUEST_FORM;
		}

		return "redirect:/feedback-requests/all";
	}

	@GetMapping("/all")
	public String showAllFeedbackRequests(Model model, Principal principal) {
		log.info("Show all feedback requests");
		boolean hrAdministrator = isHrAdministrator(principal);
		List<FeedbackRequestDTO> requests = feedbackRequestService.getAllFeedbackRequests().stream()
				.filter(request -> hrAdministrator || !"360".equalsIgnoreCase(request.getFeedbackType()))
				.toList();
		model.addAttribute("requests", requests);
		model.addAttribute("canManage360", hrAdministrator);
		return DISPLAY_REQUEST_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editFeedbackRequest(@PathVariable Long id, Model model, Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireHrAdministrator(principal);
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Annual 360 assignments are immutable; rerun assignment only before responses are received.");
		}
		model.addAttribute("request", request);
		populateFormOptions(model);
		return DISPLAY_REQUEST_FORM;
	}

	@GetMapping("/code/{requestCode}")
	public ResponseEntity<FeedbackRequestDTO> getFeedbackRequestByCode(@PathVariable String requestCode,
			Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestByCode(requestCode);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireHrAdministrator(principal);
		}
		return ResponseEntity.ok(request);
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByEmployeeId(@PathVariable Long employeeId, Principal principal) {
		return ResponseEntity.ok(feedbackRequestService.getByEmployeeId(employeeId).stream()
				.filter(request -> isHrAdministrator(principal) || !"360".equalsIgnoreCase(request.getFeedbackType()))
				.toList());
	}

	@GetMapping("/type/{feedbackType}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByFeedbackType(@PathVariable String feedbackType,
			Principal principal) {
		if ("360".equalsIgnoreCase(feedbackType)) {
			requireHrAdministrator(principal);
		}
		return ResponseEntity.ok(feedbackRequestService.getByFeedbackType(feedbackType));
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByStatus(@PathVariable String status, Principal principal) {
		return ResponseEntity.ok(feedbackRequestService.getByStatus(status).stream()
				.filter(request -> isHrAdministrator(principal) || !"360".equalsIgnoreCase(request.getFeedbackType()))
				.toList());
	}

	@PutMapping("/{id}")
	public ResponseEntity<FeedbackRequestDTO> updateFeedbackRequest(@PathVariable Long id,
			@RequestBody FeedbackRequestDTO dto, Principal principal) {
		FeedbackRequestDTO existing = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(existing.getFeedbackType()) || "360".equalsIgnoreCase(dto.getFeedbackType())) {
			requireHrAdministrator(principal);
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Annual 360 assignments are managed by the annual HR assignment workflow.");
		}
		log.info("Request to update feedback request ID: {}", id);
		return ResponseEntity.ok(feedbackRequestService.updateFeedbackRequest(id, dto));
	}

	@PatchMapping("/{id}/status")
	public ResponseEntity<Void> updateStatus(@PathVariable Long id, @RequestParam String status, Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireHrAdministrator(principal);
		}
		log.info("Request to update feedback request status ID: {}", id);
		feedbackRequestService.updateStatus(id, status);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteFeedbackRequest(@PathVariable Long id, Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireHrAdministrator(principal);
		}
		log.info("Request to delete feedback request ID: {}", id);
		feedbackRequestService.deleteFeedbackRequest(id);
		return ResponseEntity.noContent().build();
	}

	private void populateFormOptions(Model model) {
		model.addAttribute("goalSheets", goalSheetService.getAllGoalSheets());
		model.addAttribute("performancePlans", performancePlanService.getAllPerformancePlans());
		model.addAttribute("performanceReviews", performanceReviewService.getAllPerformanceReviews());
		model.addAttribute("employees", employeeRepository.findAll());
	}

	private void requireCanRequestForEmployee(Long employeeId, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
		if (employeeId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an employee for this request.");
		}
		if (actor.getId().equals(employeeId)) {
			return;
		}
		boolean isDirectReport = employeeRepository.findByManagerId(actor.getId()).stream()
				.anyMatch(employee -> employee.getId().equals(employeeId));
		if (!isDirectReport) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"You can request feedback only for yourself or your direct reports.");
		}
	}

	private Employee getCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to request feedback.");
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		if (user.getEmailAddress() == null || user.getEmailAddress().isBlank()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account is not linked to an employee profile.");
		}
		return employeeRepository.findByEmailIgnoreCase(user.getEmailAddress().trim())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "No employee profile matches your account."));
	}

	private boolean isAdmin(Principal principal) {
		return principal != null && userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "APPROVER".equalsIgnoreCase(role) || "ROLE_APPROVER".equalsIgnoreCase(role));
	}

	private void requireHrAdministrator(Principal principal) {
		if (!isHrAdministrator(principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the HR Administrator can manage annual 360-degree feedback.");
		}
	}

	private boolean isHrAdministrator(Principal principal) {
		return principal != null && userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "HR_ADMIN".equalsIgnoreCase(role) || "ROLE_HR_ADMIN".equalsIgnoreCase(role)
						|| "HR_ADMINISTRATOR".equalsIgnoreCase(role)
						|| "ROLE_HR_ADMINISTRATOR".equalsIgnoreCase(role));
	}
}
