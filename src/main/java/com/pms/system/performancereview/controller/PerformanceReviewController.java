package com.pms.system.performancereview.controller;

import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.validation.BindingResult;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.performancereview.service.PerformanceReviewService;
import com.pms.system.performanceplan.service.PerformancePlanService;
import com.pms.system.pms.dto.PerformancePlanDTO;
import com.pms.system.pms.dto.PerformanceReviewDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/performance-reviews")
@RequiredArgsConstructor
@Slf4j
public class PerformanceReviewController {

	private final PerformanceReviewService performanceReviewService;
	private final PerformancePlanService performancePlanService;
	private final UserRepository userRepository;
	private final EmployeeRepository employeeRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final FeedbackRequestService feedbackRequestService;

	private static String DISPLAY_REVIEW_LIST = "performancereview/performance-review-list";
	private static String DISPLAY_REVIEW_FORM = "performancereview/performance-review-form";

	@GetMapping
	public String index() {
		return "redirect:/performance-reviews/all";
	}

	@GetMapping("/all")
	public String showAllPerformanceReviews(Model model, Principal principal) {
		log.info("Show all performance reviews");
		boolean administrator = isAdmin(principal);
		Set<Long> visibleEmployeeIds = administrator ? Set.of() : getVisibleEmployeeIds(principal);
		Long currentEmployeeId = administrator ? null : getCurrentEmployee(principal).getId();
		List<PerformanceReviewDTO> reviews = performanceReviewService.getAllPerformanceReviews().stream()
				.filter(review -> administrator || visibleEmployeeIds.contains(review.getEmployeeId())
						|| currentEmployeeId.equals(review.getOsmReviewerId())
						|| currentEmployeeId.equals(review.getHrChiefReviewerId())
						|| currentEmployeeId.equals(review.getSupervisorId()))
				.toList();
		model.addAttribute("reviews", reviews);
		model.addAttribute("currentEmployeeId", currentEmployeeId);
		model.addAttribute("currentUserIsAdmin", administrator);
		model.addAttribute("canManage360", isHrAdministrator(principal));
		if (isHrAdministrator(principal)) {
			model.addAttribute("activePerformanceCycles",
					performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc());
		}
		return DISPLAY_REVIEW_LIST;
	}

	@GetMapping("/form")
	public String showForm(Model model, Principal principal) {
		List<PerformancePlanDTO> plans = getVisiblePlans(principal);
		model.addAttribute("plans", plans);
		model.addAttribute("employees", employeeRepository.findAll());
		model.addAttribute("canConfigureContractReview", isAdmin(principal));
		model.addAttribute("review", new PerformanceReviewDTO());
		return DISPLAY_REVIEW_FORM;
	}

	@PostMapping("/save")
	public String save(@ModelAttribute("review") @jakarta.validation.Valid PerformanceReviewDTO review,
			BindingResult result, Model model, RedirectAttributes redirectAttributes, Principal principal) {
		log.info("Save performance review");
		if (result.hasErrors()) {
			model.addAttribute("plans", getVisiblePlans(principal));
			model.addAttribute("employees", employeeRepository.findAll());
			model.addAttribute("canConfigureContractReview", isAdmin(principal));
			model.addAttribute("error", "Enter valid ratings between 1 and 5 and complete the required review fields.");
			return DISPLAY_REVIEW_FORM;
		}
		try {
			if (review.getId() == null) {
				requireCanAccessPlan(review.getPerformancePlanId(), principal);
			} else {
				PerformanceReviewDTO existing = performanceReviewService.getPerformanceReviewById(review.getId());
				requireCanAccessPlan(existing.getPerformancePlanId(), principal);
				requireCanAccessPlan(review.getPerformancePlanId(), principal);
			}
			if (Boolean.TRUE.equals(review.getContractPositionReview()) && !isAdmin(principal)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN,
						"Only an administrator can assign reviewers for a contract-position appraisal.");
			}
			if (review.getId() == null) {
				performanceReviewService.createPerformanceReview(review);
			} else {
				performanceReviewService.updatePerformanceReview(review.getId(), review);
			}
			redirectAttributes.addFlashAttribute("successMessage", "Performance review saved successfully!");
		} catch (IllegalArgumentException | IllegalStateException e) {
			model.addAttribute("plans", getVisiblePlans(principal));
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		} catch (DataIntegrityViolationException e) {
			log.warn("Duplicate performance review rejected for plan {} and type {}", review.getPerformancePlanId(),
					review.getReviewType());
			redirectAttributes.addFlashAttribute("error",
					"A review of this type already exists for the selected performance plan.");
		}
		return "redirect:/performance-reviews/all";
	}

	@PostMapping("/{id}/employee-sign-off")
	public String employeeSignOff(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
		try {
			Employee employee = getCurrentEmployee(principal);
			performanceReviewService.signOffByEmployee(id, employee.getId(), principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "Employee sign-off recorded.");
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@PostMapping("/{id}/self-assessment")
	public String submitSelfAssessment(@PathVariable Long id, @jakarta.validation.constraints.DecimalMin("1.0")
			@jakarta.validation.constraints.DecimalMax("5.0") @org.springframework.web.bind.annotation.RequestParam Double rating,
			@RequestParam(required = false) String comments, Principal principal, RedirectAttributes redirectAttributes) {
		try {
			Employee employee = getCurrentEmployee(principal);
			performanceReviewService.submitSelfAssessment(id, employee.getId(), rating, comments, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "Self-assessment submitted.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@PostMapping("/{id}/supervisor-assessment")
	public String submitSupervisorAssessment(@PathVariable Long id,
			@RequestParam(required = false) Double rating, @RequestParam(required = false) String comments, Principal principal,
			@RequestParam(required = false) Double corporateScore,
			RedirectAttributes redirectAttributes) {
		try {
			Employee employee = getCurrentEmployee(principal);
			performanceReviewService.submitSupervisorAssessment(id, employee.getId(), rating, corporateScore,
					comments, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "Supervisor assessment submitted.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@PostMapping("/{id}/complete-360")
	public String complete360(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
		try {
			Employee employee = getCurrentEmployee(principal);
			performanceReviewService.complete360FeedbackStage(id, employee.getId(), principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "360 feedback is complete; appraisal sign-off is now available.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@PostMapping("/360/assign")
	public String assignAnnual360(@RequestParam Long performanceCycleId, Principal principal,
			RedirectAttributes redirectAttributes) {
		if (!isHrAdministrator(principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the HR Administrator can manage annual 360-degree assignments.");
		}
		try {
			redirectAttributes.addFlashAttribute("successMessage",
					feedbackRequestService.assignAnnual360ForCycle(performanceCycleId, principal.getName()));
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@PostMapping("/{id}/osm-review")
	public String submitOsmReview(@PathVariable Long id, @RequestParam(required = false) String comments,
			Principal principal, RedirectAttributes redirectAttributes) {
		try {
			Employee employee = getCurrentEmployee(principal);
			performanceReviewService.submitOsmReview(id, employee.getId(), comments, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "OSM review submitted to HR Chief.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@PostMapping("/{id}/hr-chief-review")
	public String submitHrChiefReview(@PathVariable Long id, @RequestParam(required = false) String comments,
			Principal principal, RedirectAttributes redirectAttributes) {
		try {
			Employee employee = getCurrentEmployee(principal);
			performanceReviewService.submitHrChiefReview(id, employee.getId(), comments, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "HR Chief review submitted to the supervisor.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@PostMapping("/{id}/supervisor-sign-off")
	public String supervisorSignOff(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
		try {
			Employee employee = getCurrentEmployee(principal);
			performanceReviewService.signOffBySupervisor(id, employee.getId(), principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "Supervisor sign-off recorded.");
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@PostMapping("/{id}/release-rating")
	public String releaseRating(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
		try {
			Employee employee = getCurrentEmployee(principal);
			performanceReviewService.releaseFinalRating(id, employee.getId(), principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "Final rating released to the employee.");
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model, Principal principal) {
		PerformanceReviewDTO review = performanceReviewService.getPerformanceReviewById(id);
		requireCanAccessPlan(review.getPerformancePlanId(), principal);
		List<PerformancePlanDTO> plans = getVisiblePlans(principal);
		model.addAttribute("review", review);
		model.addAttribute("plans", plans);
		model.addAttribute("employees", employeeRepository.findAll());
		model.addAttribute("canConfigureContractReview", isAdmin(principal));
		return DISPLAY_REVIEW_FORM;
	}

	@GetMapping("/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes, Principal principal) {
		log.info("Delete performance review: {}", id);
		if (!isAdmin(principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only administrators can remove draft reviews.");
		}
		PerformanceReviewDTO review = performanceReviewService.getPerformanceReviewById(id);
		performanceReviewService.deletePerformanceReview(id);
		redirectAttributes.addFlashAttribute("successMessage", "Performance review deleted successfully!");
		return "redirect:/performance-reviews/all";
	}

	private Employee getCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to complete this review action.");
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		if (user.getEmailAddress() == null || user.getEmailAddress().isBlank()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Your account must have an employee email address to sign off a review.");
		}
		return employeeRepository.findByEmailIgnoreCase(user.getEmailAddress().trim())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
						"No employee profile matches your account email address."));
	}

	private boolean isAdmin(Principal principal) {
		if (principal == null) {
			return false;
		}
		return userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "APPROVER".equalsIgnoreCase(role) || "ROLE_APPROVER".equalsIgnoreCase(role));
	}

	private boolean isHrAdministrator(Principal principal) {
		if (principal == null) {
			return false;
		}
		return userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "HR_ADMIN".equalsIgnoreCase(role) || "ROLE_HR_ADMIN".equalsIgnoreCase(role)
						|| "HR_ADMINISTRATOR".equalsIgnoreCase(role)
						|| "ROLE_HR_ADMINISTRATOR".equalsIgnoreCase(role));
	}

	private Set<Long> getVisibleEmployeeIds(Principal principal) {
		Employee employee = getCurrentEmployee(principal);
		Set<Long> visibleIds = employeeRepository.findByManagerId(employee.getId()).stream().map(Employee::getId)
				.collect(Collectors.toSet());
		visibleIds.add(employee.getId());
		return visibleIds;
	}

	private List<PerformancePlanDTO> getVisiblePlans(Principal principal) {
		if (isAdmin(principal)) {
			return performancePlanService.getAllPerformancePlans();
		}
		return getVisibleEmployeeIds(principal).stream()
				.flatMap(employeeId -> performancePlanService.getByEmployeeId(employeeId).stream())
				.collect(Collectors.toMap(PerformancePlanDTO::getId, plan -> plan, (first, ignored) -> first))
				.values().stream().toList();
	}

	private void requireCanAccessPlan(Long performancePlanId, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		Long employeeId = performancePlanService.getPerformancePlanById(performancePlanId).getEmployeeId();
		if (!getVisibleEmployeeIds(principal).contains(employeeId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access this employee's appraisal.");
		}
	}
}
