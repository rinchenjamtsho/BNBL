package com.pms.system.performancereview.controller;

import java.security.Principal;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
import jakarta.servlet.http.HttpServletRequest;

import com.lowagie.text.DocumentException;
import com.pms.system.employee.EmployeeIdentityResolver;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.performancereview.service.PerformanceReviewService;
import com.pms.system.performancereview.service.RatingDistributionExportService;
import com.pms.system.performanceplan.service.PerformancePlanService;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.PerformancePlanDTO;
import com.pms.system.pms.dto.PerformanceReviewDTO;
import com.pms.system.pms.dto.RatingDistributionDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.goalsheet.GoalAppraiserEligibility;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.performancereview.service.ExecutiveFinalRatingService;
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
	private final ExecutiveFinalRatingService executiveFinalRatingService;
	private final AuditLogService auditLogService;
	private final RatingDistributionExportService ratingDistributionExportService;

	private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Thimphu");
	private static final DateTimeFormatter REPORT_TIMESTAMP_FORMAT =
			DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX");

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
		boolean chiefExecutive = isChiefExecutive(principal);
		Set<Long> visibleEmployeeIds = administrator || chiefExecutive ? Set.of() : getVisibleEmployeeIds(principal);
		Long currentEmployeeId = administrator && !chiefExecutive ? null : getCurrentEmployee(principal).getId();
		boolean ratingReleaseAdministrator = isRatingReleaseAdministrator(principal);
		boolean executive = isExecutive(principal);
		List<PerformanceReviewDTO> allReviews = performanceReviewService.getAllPerformanceReviews();
		Set<Long> convergenceReviewIds = currentEmployeeId == null ? Set.of()
				: allReviews.stream()
						.filter(review -> performanceReviewService.canConvergeRating(review.getId(), currentEmployeeId,
								principal.getName()))
						.map(PerformanceReviewDTO::getId)
						.collect(Collectors.toSet());
		List<PerformanceReviewDTO> reviews = allReviews.stream()
				.filter(review -> administrator || chiefExecutive || visibleEmployeeIds.contains(review.getEmployeeId())
						|| currentEmployeeId.equals(review.getOsmReviewerId())
						|| currentEmployeeId.equals(review.getHrChiefReviewerId())
						|| currentEmployeeId.equals(review.getSupervisorId())
						|| convergenceReviewIds.contains(review.getId()))
				.map(review -> {
					hidePreliminaryRatingFromSubject(review, currentEmployeeId);
					boolean subject = currentEmployeeId != null && currentEmployeeId.equals(review.getEmployeeId());
					if (!subject || review.getFinalRatingReleasedAt() != null) {
						review.setRatingHistory(performanceReviewService.getRatingConvergenceHistory(review.getId()));
					}
					return review;
				})
				.toList();
		model.addAttribute("reviews", reviews);
		model.addAttribute("currentEmployeeId", currentEmployeeId);
		model.addAttribute("currentUserIsAdmin", administrator);
		model.addAttribute("convergenceReviewIds", convergenceReviewIds);
		model.addAttribute("canReleaseFinalRating", ratingReleaseAdministrator);
		model.addAttribute("canViewExecutiveFinalRating", executive);
		model.addAttribute("canViewExecutiveFinal360Rating", executive);
		model.addAttribute("canViewRatingDistribution", chiefExecutive || executive || ratingReleaseAdministrator);
		return DISPLAY_REVIEW_LIST;
	}

	@GetMapping("/rating-distribution")
	public String ratingDistribution(@RequestParam(required = false) Long cycleId, Model model, Principal principal,
			HttpServletRequest request) {
		requireRatingDistributionAccess(principal);
		RatingDistributionExportService.ReportData report = createRatingDistributionReport(cycleId, principal);
		recordRatingDistributionActivity(report, cycleId, principal, request, AuditActionType.VIEWED, "VIEW");
		model.addAttribute("cycles", performanceCycleRepository.findAllByOrderByPerformanceYearDescStartDateDesc());
		model.addAttribute("selectedCycleId", cycleId);
		model.addAttribute("ratingDistribution", report.distribution());
		model.addAttribute("releasedRatingCount", report.totalCount());
		model.addAttribute("generatedAt", report.generatedAt());
		model.addAttribute("generatedBy", report.generatedBy());
		model.addAttribute("appliedCycleFilter", report.cycleLabel());
		return "performancereview/rating-distribution";
	}

	@GetMapping("/rating-distribution/export.xlsx")
	public ResponseEntity<byte[]> exportRatingDistributionExcel(@RequestParam(required = false) Long cycleId,
			Principal principal, HttpServletRequest request) {
		return exportRatingDistribution(cycleId, principal, request, "EXCEL", "xlsx",
				"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
				ratingDistributionExportService::createExcel);
	}

	@GetMapping("/rating-distribution/export.pdf")
	public ResponseEntity<byte[]> exportRatingDistributionPdf(@RequestParam(required = false) Long cycleId,
			Principal principal, HttpServletRequest request) {
		return exportRatingDistribution(cycleId, principal, request, "PDF", "pdf", MediaType.APPLICATION_PDF_VALUE,
				ratingDistributionExportService::createPdf);
	}

	@GetMapping("/rating-distribution/export.docx")
	public ResponseEntity<byte[]> exportRatingDistributionWord(@RequestParam(required = false) Long cycleId,
			Principal principal, HttpServletRequest request) {
		return exportRatingDistribution(cycleId, principal, request, "WORD", "docx",
				"application/vnd.openxmlformats-officedocument.wordprocessingml.document",
				ratingDistributionExportService::createWord);
	}

	private ResponseEntity<byte[]> exportRatingDistribution(Long cycleId, Principal principal,
			HttpServletRequest request, String format, String extension, String contentType,
			RatingDistributionExportGenerator generator) {
		requireRatingDistributionAccess(principal);
		RatingDistributionExportService.ReportData report = createRatingDistributionReport(cycleId, principal);
		byte[] file;
		try {
			file = generator.generate(report);
		} catch (IOException | DocumentException e) {
			log.error("Unable to generate released rating distribution {} export for {}", format, principal.getName(), e);
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Unable to generate the rating distribution export.", e);
		}
		recordRatingDistributionActivity(report, cycleId, principal, request, AuditActionType.EXPORTED, format);
		String cycleToken = cycleId == null ? "all-cycles" : "cycle-" + cycleId;
		String filename = "released-rating-distribution-" + cycleToken + "." + extension;
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(contentType))
				.header(HttpHeaders.CONTENT_DISPOSITION,
						org.springframework.http.ContentDisposition.attachment()
								.filename(filename, StandardCharsets.UTF_8).build().toString())
				.body(file);
	}

	private RatingDistributionExportService.ReportData createRatingDistributionReport(Long cycleId,
			Principal principal) {
		String cycleLabel = "All cycles";
		if (cycleId != null) {
			PerformanceCycle cycle = performanceCycleRepository.findById(cycleId)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Performance cycle not found."));
			cycleLabel = cycle.getCycleName() + " (" + cycle.getPerformanceYear() + ")";
		}
		List<RatingDistributionDTO> distribution = performanceReviewService.getReleasedRatingDistribution(cycleId);
		String generatedAt = OffsetDateTime.now(BUSINESS_TIME_ZONE).format(REPORT_TIMESTAMP_FORMAT)
				+ " (Asia/Thimphu)";
		return new RatingDistributionExportService.ReportData(distribution,
				distribution.stream().mapToLong(RatingDistributionDTO::count).sum(), cycleLabel, generatedAt,
				principal.getName());
	}

	private void requireRatingDistributionAccess(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to view rating distribution.");
		}
		if (!isChiefExecutive(principal) && !isExecutive(principal) && !isRatingReleaseAdministrator(principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Rating distribution is available only to Executives and HR administrators.");
		}
	}

	private void recordRatingDistributionActivity(RatingDistributionExportService.ReportData report, Long cycleId,
			Principal principal, HttpServletRequest request, AuditActionType actionType, String format) {
		String details = "reportTitle=Released Rating Distribution; format=" + format
				+ "; appliedFilters=Performance cycle: " + report.cycleLabel()
				+ "; generatedAt=" + report.generatedAt();
		auditLogService.createAuditLog(AuditLogDTO.builder()
				.logCode("AR" + UUID.randomUUID().toString().replace("-", "").substring(0, 28))
				.userId(userRepository.findByUsername(principal.getName()).map(User::getId).orElse(null))
				.username(principal.getName())
				.actionType(actionType)
				.entityType(AuditEntityType.ANALYTICS_REPORT)
				.entityId(cycleId)
				.newValue(format)
				.ipAddress(limit(request.getRemoteAddr(), 50))
				.userAgent(limit(request.getHeader("User-Agent"), 500))
				.details(details)
				.build());
	}

	private String limit(String value, int maxLength) {
		return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
	}

	@FunctionalInterface
	private interface RatingDistributionExportGenerator {
		byte[] generate(RatingDistributionExportService.ReportData report) throws IOException, DocumentException;
	}

	@GetMapping("/my-final-rating")
	public String showMyExecutiveFinalRating(Model model, Principal principal) {
		Employee employee = getExecutiveEmployee(principal);
		model.addAttribute("finalRatings", executiveFinalRatingService.getFinalRatings(employee.getId()));
		var weights = executiveFinalRatingService.getWeightConfiguration();
		model.addAttribute("individualWeightPercent",
				weights.individualWeightPercent().stripTrailingZeros().toPlainString());
		model.addAttribute("corporateWeightPercent",
				weights.corporateWeightPercent().stripTrailingZeros().toPlainString());
		model.addAttribute("canViewFinal360Rating", true);
		return "performancereview/executive-final-rating";
	}

	@GetMapping("/my-final-360-rating")
	public String showMyExecutiveFinal360Rating(Model model, Principal principal) {
		Employee employee = getExecutiveEmployee(principal);
		model.addAttribute("final360Reports", executiveFinalRatingService.getFinal360Ratings(employee.getId()));
		return "performancereview/executive-final-360-rating";
	}

	@PostMapping("/my-final-rating/{id}/calculate")
	public String calculateMyExecutiveFinalRating(@PathVariable Long id, Principal principal,
			RedirectAttributes redirectAttributes) {
		try {
			Employee employee = getExecutiveEmployee(principal);
			executiveFinalRatingService.calculateAndSave(id, employee.getId());
			redirectAttributes.addFlashAttribute("successMessage", "Your final rating was calculated and saved.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/my-final-rating";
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
			if (!isRatingReleaseAdministrator(principal)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN,
						"Only an HR administrator can release final performance ratings.");
			}
			performanceReviewService.releaseFinalRating(id, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "Final rating released to the employee.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@PostMapping("/{id}/converge")
	public String convergeRating(@PathVariable Long id, @RequestParam Double rating, @RequestParam String remarks,
			Principal principal, RedirectAttributes redirectAttributes) {
		try {
			Employee employee = getCurrentEmployee(principal);
			performanceReviewService.convergeRating(id, employee.getId(), rating, remarks, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "Rating convergence review recorded.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/performance-reviews/all";
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model, Principal principal) {
		PerformanceReviewDTO review = performanceReviewService.getPerformanceReviewById(id);
		requireCanAccessPlan(review.getPerformancePlanId(), principal);
		Long currentEmployeeId = isAdmin(principal) ? null : getCurrentEmployee(principal).getId();
		hidePreliminaryRatingFromSubject(review, currentEmployeeId);
		List<PerformancePlanDTO> plans = getVisiblePlans(principal);
		model.addAttribute("review", review);
		model.addAttribute("plans", plans);
		model.addAttribute("employees", employeeRepository.findAll());
		model.addAttribute("canConfigureContractReview", isAdmin(principal));
		return DISPLAY_REVIEW_FORM;
	}

	private void hidePreliminaryRatingFromSubject(PerformanceReviewDTO review, Long currentEmployeeId) {
		if (currentEmployeeId != null && currentEmployeeId.equals(review.getEmployeeId())) {
			review.setManagerRating(null);
			review.setRatingHistory(List.of());
			if (review.getFinalRatingReleasedAt() == null) {
				review.setConvergedRating(null);
				review.setFeedback360Score(null);
				review.setFeedback360WeightPercent(null);
			}
		}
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
		Employee employee = EmployeeIdentityResolver
				.resolve(employeeRepository, principal.getName(), user.getEmailAddress()).orElse(null);
		if (employee != null) {
			return employee;
		}
		throw new ResponseStatusException(HttpStatus.FORBIDDEN,
				"No unique employee profile matches your account. Use your employee code as the login ID or contact an administrator.");
	}

	private Employee getExecutiveEmployee(Principal principal) {
		Employee employee = getCurrentEmployee(principal);
		if (!isFinalRatingEligible(employee.getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"This page is available only to the CEO, Chiefs, and Directors.");
		}
		return employee;
	}

	private boolean isFinalRatingEligible(Long employeeId) {
		return employeeRepository.findDesignationNameByEmployeeId(employeeId)
				.map(GoalAppraiserEligibility::isFinalRatingEligible)
				.orElse(false);
	}

	private boolean isExecutive(Principal principal) {
		if (principal == null) {
			return false;
		}
		User user = userRepository.findByUsername(principal.getName()).orElse(null);
		Employee employee = user == null ? null : EmployeeIdentityResolver
				.resolve(employeeRepository, principal.getName(), user.getEmailAddress()).orElse(null);
		return employee != null && isExecutive(employee.getId());
	}

	private boolean isChiefExecutive(Principal principal) {
		if (principal == null) {
			return false;
		}
		User user = userRepository.findByUsername(principal.getName()).orElse(null);
		if (user == null) {
			return false;
		}
		boolean roleMatches = user.getUserRoles().stream()
				.map(userRole -> userRole.getRole().getRoleName())
				.filter(java.util.Objects::nonNull)
				.anyMatch(role -> "CEO".equalsIgnoreCase(role.trim())
						|| "ROLE_CEO".equalsIgnoreCase(role.trim()));
		if (roleMatches) {
			return true;
		}
		Employee employee = EmployeeIdentityResolver
				.resolve(employeeRepository, principal.getName(), user.getEmailAddress()).orElse(null);
		if (employee == null) {
			return false;
		}
		String title = employee.getPositionJobTitle() == null ? ""
				: employee.getPositionJobTitle().toLowerCase(java.util.Locale.ROOT);
		String designation = employee.getDesignationCode() == null ? ""
				: employee.getDesignationCode().toLowerCase(java.util.Locale.ROOT);
		return title.contains("ceo") || title.contains("chief executive") || designation.contains("ceo");
	}

	private boolean isExecutive(Long employeeId) {
		return employeeRepository.findDesignationNameByEmployeeId(employeeId)
				.map(GoalAppraiserEligibility::isExecutive)
				.orElse(false);
	}

	private boolean isAdmin(Principal principal) {
		if (principal == null) {
			return false;
		}
		return userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.filter(java.util.Objects::nonNull)
				.anyMatch(role -> List.of("ADMIN", "ROLE_ADMIN", "APPROVER", "ROLE_APPROVER",
						"HR_ADMIN", "ROLE_HR_ADMIN", "HR_ADMINISTRATOR", "ROLE_HR_ADMINISTRATOR",
						"CHIEF_HR", "ROLE_CHIEF_HR").contains(role.trim().toUpperCase(java.util.Locale.ROOT)));
	}

	private boolean isRatingReleaseAdministrator(Principal principal) {
		if (principal == null) {
			return false;
		}
		return userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.filter(java.util.Objects::nonNull)
				.map(role -> role.trim().toUpperCase(java.util.Locale.ROOT).replace(' ', '_')
						.replaceFirst("^ROLE_", ""))
				.anyMatch(role -> List.of("ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR").contains(role));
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
