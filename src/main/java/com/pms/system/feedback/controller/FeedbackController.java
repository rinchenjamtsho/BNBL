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

import com.pms.system.goal.service.GoalService;
import com.pms.system.feedback.service.FeedbackService;
import com.pms.system.feedback.service.FeedbackQuestionService;
import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.employee.EmployeeIdentityResolver;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.dto.FeedbackDTO;
import com.pms.system.pms.dto.FeedbackAnswerDTO;
import com.pms.system.pms.dto.FeedbackQuestionDTO;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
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
	private final FeedbackQuestionService feedbackQuestionService;
	private final UserRepository userRepository;
	private final EmployeeRepository employeeRepository;
	private final FeedbackRequestService feedbackRequestService;
	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackRequestReviewerRepository reviewerRepository;
	private final FeedbackRepository feedbackRepository;
	private final RatingScaleRepository ratingScaleRepository;
	private final GoalSheetService goalSheetService;
	private final GoalService goalService;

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
		if (user == null) {
			model.addAttribute("feedbackList", List.of());
			model.addAttribute("assignedRequests", List.of());
			model.addAttribute("privacyError", "Your signed-in account could not be matched to a user profile.");
			return "feedback/my-feedback";
		}

		Employee employee = EmployeeIdentityResolver
				.resolve(employeeRepository, principal.getName(), user.getEmailAddress()).orElse(null);
		if (employee == null) {
			model.addAttribute("feedbackList", List.of());
			model.addAttribute("assignedRequests", List.of());
			model.addAttribute("privacyError",
					"No employee profile matches your account email or login ID. Link the account email or use the employee code as the login ID.");
			return "feedback/my-feedback";
		}

		Long employeeId = employee.getId();
		List<FeedbackDTO> feedbackList = feedbackService.getByEmployeeId(employee.getId()).stream()
				.filter(feedback -> !is360Feedback(feedback))
				.toList();
		feedbackList.stream().filter(feedback -> Boolean.TRUE.equals(feedback.getIsAnonymous())).forEach(feedback -> {
			feedback.setReviewerId(null);
			feedback.setReviewerName(null);
		});
		model.addAttribute("feedbackList", feedbackList);
		List<FeedbackRequestDTO> assignedRequests = reviewerRepository
				.findByReviewerIdWithFeedbackRequest(employeeId).stream()
				.filter(assignment -> assignment.getFeedbackRequest() != null)
				.map(assignment -> feedbackRequestService.getFeedbackRequestById(assignment.getFeedbackRequest().getId()))
				.filter(request -> "PENDING".equalsIgnoreCase(request.getStatus())
						|| ("NOMINATIONS".equalsIgnoreCase(request.getStatus())
								&& "360".equalsIgnoreCase(request.getFeedbackType())))
				.filter(request -> !"PENDING".equalsIgnoreCase(request.getStatus())
						|| request.getDeadline() == null
						|| !java.time.LocalDateTime.parse(request.getDeadline()).isBefore(java.time.LocalDateTime.now()))
				.filter(request -> !feedbackRepository.existsByFeedbackRequestIdAndReviewerId(request.getId(), employeeId))
				.toList();
		model.addAttribute("assignedRequests", assignedRequests);
		model.addAttribute("hasAssignedRequests", !assignedRequests.isEmpty());
		return "feedback/my-feedback";
	}

	private boolean is360Feedback(FeedbackDTO feedback) {
		if ("360".equalsIgnoreCase(feedback.getFeedbackSource())
				|| "360".equalsIgnoreCase(feedback.getFeedbackType())) {
			return true;
		}
		return feedback.getFeedbackRequestId() != null
				&& feedbackRequestRepository.findById(feedback.getFeedbackRequestId())
						.map(request -> "360".equalsIgnoreCase(request.getFeedbackType()))
						.orElse(false);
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
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			try {
				feedbackQuestionService.getQuestionsForRequest(requestId);
			} catch (IllegalStateException e) {
				throw new org.springframework.web.server.ResponseStatusException(
						org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
			}
		}
		FeedbackDTO feedback = new FeedbackDTO();
		feedback.setFeedbackCode("FB" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		feedback.setEmployeeId(request.getEmployeeId());
		feedback.setReviewerId(employee.getId());
		feedback.setFeedbackRequestId(requestId);
		feedback.setFeedbackSource("360".equalsIgnoreCase(request.getFeedbackType()) ? "360" : request.getFeedbackType());
		feedback.setIsAnonymous("360".equalsIgnoreCase(request.getFeedbackType()));
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			initializeQuestionnaireAnswers(feedback, requestId);
		}
		model.addAttribute("feedback", feedback);
		model.addAttribute("isAssignedResponse", true);
		model.addAttribute("canSelectReviewer", false);
		model.addAttribute("currentReviewerName", employee.getEmployeeName());
		model.addAttribute("is360Questionnaire", "360".equalsIgnoreCase(request.getFeedbackType()));
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			model.addAttribute("isSelfAssessment", employee.getId().equals(request.getEmployeeId()));
			add360RatingScaleModel(model);
			addQuestionnaireSectionsModel(model, feedback);
			model.addAttribute("appraiseeName", employeeRepository.findById(request.getEmployeeId())
					.map(Employee::getEmployeeName).orElse("Appraisee"));
			model.addAttribute("appraiseeCode", request.getRequestCode());
		}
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
			} else {
				if (feedbackDTO.getId() == null) {
					Employee employee = findCurrentEmployee(principal);
					if (employee == null) {
						throw new IllegalArgumentException(
								"No employee profile matches your account. Link your account email or use your employee code as the login ID.");
					}
					feedbackDTO.setReviewerId(employee.getId());
				}
				applyGoalAssociation(feedbackDTO);
				feedbackDTO.setFeedbackType("CONSTRUCTIVE");
				feedbackDTO.setFeedbackSource("GOAL_SHEET");
				feedbackDTO.setRating(null);
				if (feedbackDTO.getNotificationPriority() == null) {
					feedbackDTO.setNotificationPriority("MEDIUM");
				}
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

	private void applyGoalAssociation(FeedbackDTO feedback) {
		if (feedback.getGoalSheetId() == null || feedback.getGoalId() == null) {
			throw new IllegalArgumentException("Select a goal sheet and goal for this feedback.");
		}
		GoalSheetDTO goalSheet;
		try {
			goalSheet = goalSheetService.getGoalSheetById(feedback.getGoalSheetId());
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("Select a valid goal sheet.");
		}
		if (!Boolean.TRUE.equals(goalSheet.getActive()) || goalSheet.getEmployeeId() == null) {
			throw new IllegalArgumentException("Select an active goal sheet assigned to an employee.");
		}
		GoalDTO goal = goalService.getByGoalSheetId(goalSheet.getId()).stream()
				.filter(item -> feedback.getGoalId().equals(item.getId())).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Select a goal belonging to the chosen goal sheet."));
		feedback.setEmployeeId(goalSheet.getEmployeeId());
		feedback.setGoalTitle(goal.getGoalTitle());
	}

	@GetMapping("/all")
	public String showAllFeedback(Model model, Authentication authentication) {
		log.info("Show all feedback");
		List<FeedbackDTO> feedbackList = feedbackService.getAllFeedback().stream()
				.filter(feedback -> !is360Feedback(feedback)).toList();
		model.addAttribute("feedbackList", feedbackList);
		model.addAttribute("canManageFeedback", authentication.getAuthorities().stream()
				.anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())));
		return DISPLAY_FEEDBACK_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editFeedback(@PathVariable Long id, Model model, Principal principal) {
		FeedbackDTO feedback = feedbackService.getFeedbackById(id);
		requireHrAdministratorFor360(feedback, principal);
		model.addAttribute("feedback", feedback);
		prepareFeedbackFormModel(model, principal, feedback);
		return DISPLAY_FEEDBACK_FORM;
	}

	@GetMapping("/code/{feedbackCode}")
	public ResponseEntity<FeedbackDTO> getFeedbackByCode(@PathVariable String feedbackCode, Principal principal) {
		FeedbackDTO feedback = feedbackService.getFeedbackByCode(feedbackCode);
		requireHrAdministratorFor360(feedback, principal);
		return ResponseEntity.ok(feedback);
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<FeedbackDTO>> getByEmployeeId(@PathVariable Long employeeId, Principal principal) {
		return ResponseEntity.ok(filter360ForNonHr(feedbackService.getByEmployeeId(employeeId), principal));
	}

	@GetMapping("/reviewer/{reviewerId}")
	public ResponseEntity<List<FeedbackDTO>> getByReviewerId(@PathVariable Long reviewerId, Principal principal) {
		return ResponseEntity.ok(filter360ForNonHr(feedbackService.getByReviewerId(reviewerId), principal));
	}

	@GetMapping("/goal-sheet/{goalSheetId}")
	public ResponseEntity<List<FeedbackDTO>> getByGoalSheetId(@PathVariable Long goalSheetId, Principal principal) {
		return ResponseEntity.ok(filter360ForNonHr(feedbackService.getByGoalSheetId(goalSheetId), principal));
	}

	@GetMapping("/goal/{goalId}")
	public ResponseEntity<List<FeedbackDTO>> getByGoalId(@PathVariable Long goalId, Principal principal) {
		return ResponseEntity.ok(filter360ForNonHr(feedbackService.getByGoalId(goalId), principal));
	}

	@GetMapping("/type/{feedbackType}")
	public ResponseEntity<List<FeedbackDTO>> getByFeedbackType(@PathVariable String feedbackType, Principal principal) {
		if ("360".equalsIgnoreCase(feedbackType)) {
			requireHrAdministrator(principal);
		}
		return ResponseEntity.ok(filter360ForNonHr(feedbackService.getByFeedbackType(feedbackType), principal));
	}

	@GetMapping("/source/{feedbackSource}")
	public ResponseEntity<List<FeedbackDTO>> getByFeedbackSource(@PathVariable String feedbackSource, Principal principal) {
		if ("360".equalsIgnoreCase(feedbackSource)) {
			requireHrAdministrator(principal);
		}
		return ResponseEntity.ok(filter360ForNonHr(feedbackService.getByFeedbackSource(feedbackSource), principal));
	}

	@GetMapping("/unacknowledged/{employeeId}")
	public ResponseEntity<List<FeedbackDTO>> getUnacknowledgedFeedback(@PathVariable Long employeeId, Principal principal) {
		return ResponseEntity.ok(filter360ForNonHr(feedbackService.getUnacknowledgedFeedback(employeeId), principal));
	}

	@PutMapping("/{id}")
	public ResponseEntity<FeedbackDTO> updateFeedback(@PathVariable Long id, @RequestBody FeedbackDTO dto,
			Principal principal) {
		log.info("Request to update feedback ID: {}", id);
		requireHrAdministratorFor360(feedbackService.getFeedbackById(id), principal);
		return ResponseEntity.ok(feedbackService.updateFeedback(id, dto));
	}

	@PatchMapping("/{id}/acknowledge")
	public ResponseEntity<Void> acknowledgeFeedback(@PathVariable Long id, Principal principal) {
		log.info("Request to acknowledge feedback ID: {}", id);
		requireHrAdministratorFor360(feedbackService.getFeedbackById(id), principal);
		feedbackService.acknowledgeFeedback(id);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteFeedback(@PathVariable Long id, Principal principal) {
		log.info("Request to delete feedback ID: {}", id);
		requireHrAdministratorFor360(feedbackService.getFeedbackById(id), principal);
		feedbackService.deleteFeedback(id);
		return ResponseEntity.noContent().build();
	}
	private Employee getCurrentEmployee(Principal principal) {
		Employee employee = findCurrentEmployee(principal);
		if (employee != null) {
			return employee;
		}
		throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,
				"No employee profile matches your account.");
	}

	private Employee findCurrentEmployee(Principal principal) {
		if (principal == null) {
			return null;
		}
		java.util.Optional<User> user = userRepository.findByUsername(principal.getName());
		return user.map(account -> EmployeeIdentityResolver
				.resolve(employeeRepository, principal.getName(), account.getEmailAddress()).orElse(null))
				.orElse(null);
	}

	private void prepareFeedbackFormModel(Model model, Principal principal, FeedbackDTO feedback) {
		model.addAttribute("is360Questionnaire", false);
		model.addAttribute("isAssignedResponse", feedback.getFeedbackRequestId() != null);
		if (feedback.getFeedbackRequestId() != null) {
			Employee employee = getCurrentEmployee(principal);
			model.addAttribute("canSelectReviewer", false);
			model.addAttribute("currentReviewerName", employee.getEmployeeName());
			feedbackRequestRepository.findById(feedback.getFeedbackRequestId())
					.filter(request -> "360".equalsIgnoreCase(request.getFeedbackType()))
					.ifPresent(request -> {
						model.addAttribute("is360Questionnaire", true);
						model.addAttribute("appraiseeName", employeeRepository.findById(request.getEmployeeId())
								.map(Employee::getEmployeeName).orElse("Appraisee"));
						model.addAttribute("appraiseeCode", request.getRequestCode());
						model.addAttribute("isSelfAssessment", employee.getId().equals(request.getEmployeeId()));
						add360RatingScaleModel(model);
						initializeQuestionnaireAnswers(feedback, request.getId());
						addQuestionnaireSectionsModel(model, feedback);
					});
			return;
		}
		if (feedback.getId() == null) {
			Employee employee = findCurrentEmployee(principal);
			if (employee != null) {
				feedback.setReviewerId(employee.getId());
			} else {
				model.addAttribute("profileError",
						"No employee profile matches your account. Link your account email or use your employee code as the login ID.");
			}
			feedback.setFeedbackType("CONSTRUCTIVE");
			feedback.setFeedbackSource("GOAL_SHEET");
			feedback.setNotificationPriority("MEDIUM");
		}
		model.addAttribute("canSelectReviewer", false);
		populateGoalSelectionOptions(model);
	}

	private void populateGoalSelectionOptions(Model model) {
		List<GoalSheetDTO> goalSheets = goalSheetService.getActiveGoalSheets().stream()
				.filter(sheet -> sheet.getEmployeeId() != null).toList();
		List<GoalDTO> goals = goalSheets.stream()
				.flatMap(sheet -> goalService.getByGoalSheetId(sheet.getId()).stream()).toList();
		model.addAttribute("goalSheets", goalSheets);
		model.addAttribute("feedbackGoals", goals);
	}

	private void initializeQuestionnaireAnswers(FeedbackDTO feedback, Long requestId) {
		List<FeedbackQuestionDTO> questions = feedbackQuestionService.getQuestionsForRequest(requestId);
		java.util.Map<Long, FeedbackAnswerDTO> existingAnswers = feedback.getQuestionnaireAnswers() == null
				? java.util.Map.of()
				: feedback.getQuestionnaireAnswers().stream()
						.filter(answer -> answer.getQuestionId() != null)
						.collect(java.util.stream.Collectors.toMap(
								FeedbackAnswerDTO::getQuestionId, answer -> answer, (first, ignored) -> first));
		List<FeedbackAnswerDTO> answers = questions.stream().map(question -> {
			FeedbackAnswerDTO answer = existingAnswers.getOrDefault(question.getId(), new FeedbackAnswerDTO());
			answer.setQuestionId(question.getId());
			answer.setQuestionText(question.getQuestionText());
			answer.setCategory(question.getCategory());
			return answer;
		}).toList();
		feedback.setQuestionnaireAnswers(answers);
	}

	private void add360RatingScaleModel(Model model) {
		List<com.pms.system.pms.entity.RatingScale> scales =
				ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc();
		model.addAttribute("ratingScales", scales);
		model.addAttribute("minimumFeedbackRating", scales.stream()
				.map(com.pms.system.pms.entity.RatingScale::getRatingValue)
				.filter(java.util.Objects::nonNull).min(Double::compareTo).orElse(1.0));
		model.addAttribute("maximumFeedbackRating", scales.stream()
				.map(com.pms.system.pms.entity.RatingScale::getRatingValue)
				.filter(java.util.Objects::nonNull).max(Double::compareTo).orElse(5.0));
	}

	private record IndexedQuestionnaireAnswer(int index, FeedbackAnswerDTO answer) {}

	private record QuestionnaireSection(String category, List<IndexedQuestionnaireAnswer> answers) {}

	private void addQuestionnaireSectionsModel(Model model, FeedbackDTO feedback) {
		java.util.Map<String, List<IndexedQuestionnaireAnswer>> grouped = new java.util.LinkedHashMap<>();
		if (feedback.getQuestionnaireAnswers() != null) {
			for (int index = 0; index < feedback.getQuestionnaireAnswers().size(); index++) {
				FeedbackAnswerDTO answer = feedback.getQuestionnaireAnswers().get(index);
				String category = answer.getCategory() == null || answer.getCategory().isBlank()
						? "General"
						: answer.getCategory().trim();
				grouped.computeIfAbsent(category, ignored -> new java.util.ArrayList<>())
						.add(new IndexedQuestionnaireAnswer(index, answer));
			}
		}
		model.addAttribute("questionnaireSections", grouped.entrySet().stream()
				.map(entry -> new QuestionnaireSection(entry.getKey(), entry.getValue()))
				.toList());
	}

	private boolean isAdmin(Principal principal) {
		return principal != null && userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "APPROVER".equalsIgnoreCase(role) || "ROLE_APPROVER".equalsIgnoreCase(role));
	}

	private boolean isHrAdministrator(Principal principal) {
		boolean authorityMatch = principal instanceof Authentication authentication
				&& authentication.getAuthorities().stream().anyMatch(authority ->
						"ROLE_ADMIN".equals(authority.getAuthority())
								|| "ROLE_HR_ADMIN".equals(authority.getAuthority())
								|| "ROLE_HR_ADMINISTRATOR".equals(authority.getAuthority()));
		boolean accountRoleMatch = principal != null && userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "HR_ADMIN".equalsIgnoreCase(role) || "ROLE_HR_ADMIN".equalsIgnoreCase(role)
						|| "HR_ADMINISTRATOR".equalsIgnoreCase(role)
						|| "ROLE_HR_ADMINISTRATOR".equalsIgnoreCase(role));
		return authorityMatch || accountRoleMatch;
	}

	private void requireHrAdministrator(Principal principal) {
		if (!isHrAdministrator(principal)) {
			throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,
					"Only the HR Administrator can view confidential 360-degree feedback.");
		}
	}

	private List<FeedbackDTO> filter360ForNonHr(List<FeedbackDTO> feedbackList, Principal principal) {
		return isHrAdministrator(principal) ? feedbackList
				: feedbackList.stream().filter(feedback -> !is360Feedback(feedback)).toList();
	}

	private void requireHrAdministratorFor360(FeedbackDTO feedback, Principal principal) {
		if (is360Feedback(feedback) && !isHrAdministrator(principal)) {
			throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,
					"Only the HR Administrator can manage confidential 360-degree feedback.");
		}
	}
}
