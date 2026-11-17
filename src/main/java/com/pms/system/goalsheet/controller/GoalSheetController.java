package com.pms.system.goalsheet.controller;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.lowagie.text.DocumentException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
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

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.GoalReviewStatus;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.goalsheet.GoalSheetFinancialYear;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.goalsheet.service.GoalSheetExportService;
import com.pms.system.goalsheet.GoalAppraiserEligibility;
import com.pms.system.goal.service.GoalService;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.DesignationGroupingDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.master.service.EmployeeGroupService;
import com.pms.system.master.service.DesignationGroupingService;
import com.pms.system.master.service.GoalSheetPermissionService;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/goal-sheets")
@Slf4j
public class GoalSheetController {

	private final GoalSheetService goalSheetService;
	private final GoalSheetExportService goalSheetExportService;
	private final GoalService goalService;
	private final GoalSheetPermissionService goalSheetPermissionService;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final RatingScaleRepository ratingScaleRepository;
	private final DesignationGroupingService designationGroupingService;
	private final EmployeeGroupService employeeGroupService;
	private final EmployeeService employeeService;
	private final EmployeeRepository employeeRepository;
	private final GoalRepository goalRepository;
	private final UserRepository userRepository;

	private static String DISPLAY_GOAL_SHEET_FORM = "goalsheet/goal-sheet-form";
	private static String DISPLAY_GOAL_SHEET_LIST = "goalsheet/goal-sheet-list";
	private static String DISPLAY_GOAL_SHEET_VIEW = "goalsheet/goal-sheet-view";

	@GetMapping
	public String index() {
		return "redirect:/goal-sheets/all";
	}

	@GetMapping("/form")
	public String showGoalSheetForm(Model model, Principal principal) {
		log.info("Get the goal sheet form");
		requireCanCreateGoalSheet(principal);
		GoalSheetDTO goalSheet = new GoalSheetDTO();
		goalSheet.setTemplateCode("STANDARD");
		model.addAttribute("goalSheet", goalSheet);
		model.addAttribute("requiresAssignedAppraiser", false);
		model.addAttribute("canSelectSupervisor", isAdmin(principal));
		model.addAttribute("canViewAssignedAppraiser", false);
		model.addAttribute("canEditGoals", false);
		model.addAttribute("showNewObjectiveRow", false);
		populateGoalSheetFormOptions(model, null);
		return DISPLAY_GOAL_SHEET_FORM;
	}

	@PostMapping("/save")
	public String saveGoalSheet(@Valid @ModelAttribute("goalSheet") GoalSheetDTO goalSheetDTO, BindingResult result,
			Model model, RedirectAttributes redirectAttributes, Principal principal) {

		if (goalSheetDTO.getId() == null) {
			requireCanCreateGoalSheet(principal);
		} else {
			requireCanEditGoalSheet(goalSheetDTO.getId(), principal);
		}
		if (result.hasErrors()) {
			populateGoalSheetFormOptions(model, goalSheetDTO.getEmployeeId());
			model.addAttribute("canSelectSupervisor", isAdmin(principal));
			model.addAttribute("canViewAssignedAppraiser",
					goalSheetDTO.getId() != null
							&& canViewAssignedAppraiser(goalSheetService.getGoalSheetById(goalSheetDTO.getId()), principal));
			model.addAttribute("requiresAssignedAppraiser",
					requiresAssignedAppraiser(goalSheetDTO.getEmployeeId(), goalSheetDTO.getTemplateCode()));
			model.addAttribute("goalSheet", goalSheetDTO);
			model.addAttribute("showNewObjectiveRow", false);
			if (goalSheetDTO.getId() != null) {
				List<GoalDTO> goals = goalService.getByGoalSheetId(goalSheetDTO.getId());
				model.addAttribute("goals", goals);
				model.addAttribute("canEditGoals", true);
				model.addAttribute("showNewObjectiveRow", goals.isEmpty());
				model.addAttribute("goalCodePreview", goalService.getNextGoalCode());
			} else {
				model.addAttribute("canEditGoals", false);
			}
			model.addAttribute("error", "Please correct the highlighted goal sheet fields.");
			return DISPLAY_GOAL_SHEET_FORM;
		}

		if (goalSheetDTO.getId() == null) {
			if (!"CorporateScorecard_Assessment".equals(goalSheetDTO.getTemplateCode())) {
				requireCanAssignToEmployee(goalSheetDTO.getEmployeeId(), principal);
			}
			if (!isAdmin(principal)) {
				goalSheetDTO.setSupervisorId(getCurrentEmployee(principal).getId());
			}
			try {
				GoalSheetDTO createdSheet = goalSheetService.createGoalSheet(goalSheetDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Goal sheet created successfully.");
				return "redirect:/goal-sheets/edit/" + createdSheet.getId() + "?tab=goals";
			} catch (IllegalArgumentException e) {
				populateGoalSheetFormOptions(model, goalSheetDTO.getEmployeeId());
				model.addAttribute("goalSheet", goalSheetDTO);
				model.addAttribute("canSelectSupervisor", isAdmin(principal));
				model.addAttribute("canViewAssignedAppraiser",
						isAdmin(principal));
				model.addAttribute("requiresAssignedAppraiser",
						requiresAssignedAppraiser(goalSheetDTO.getEmployeeId(), goalSheetDTO.getTemplateCode()));
				model.addAttribute("canEditGoals", false);
				model.addAttribute("showNewObjectiveRow", false);
				model.addAttribute("error", e.getMessage());
				return DISPLAY_GOAL_SHEET_FORM;
			}
		} else {
			try {
				goalSheetService.updateGoalSheet(goalSheetDTO.getId(), goalSheetDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Goal sheet updated successfully.");
				return "redirect:/goal-sheets/edit/" + goalSheetDTO.getId() + "?tab=goals";
			} catch (IllegalArgumentException e) {
				populateGoalSheetFormOptions(model, goalSheetDTO.getEmployeeId());
				model.addAttribute("goalSheet", goalSheetDTO);
				model.addAttribute("canSelectSupervisor", isAdmin(principal));
				model.addAttribute("canViewAssignedAppraiser",
						canViewAssignedAppraiser(goalSheetService.getGoalSheetById(goalSheetDTO.getId()), principal));
				model.addAttribute("requiresAssignedAppraiser",
						requiresAssignedAppraiser(goalSheetDTO.getEmployeeId(), goalSheetDTO.getTemplateCode()));
				model.addAttribute("canEditGoals", true);
				List<GoalDTO> goals = goalService.getByGoalSheetId(goalSheetDTO.getId());
				model.addAttribute("goals", goals);
				model.addAttribute("showNewObjectiveRow", goals.isEmpty());
				model.addAttribute("goalCodePreview", goalService.getNextGoalCode());
				model.addAttribute("error", e.getMessage());
				return DISPLAY_GOAL_SHEET_FORM;
			}
		}
	}

	@GetMapping("/all")
	public String showAllGoalSheets(Model model, Principal principal) {
		log.info("Show all goal sheets");
		List<GoalSheetDTO> goalSheets;
		if (isAdmin(principal)) {
			goalSheets = goalSheetService.getAllGoalSheets();
		} else {
			Employee actor = getCurrentEmployee(principal);
			Set<Long> visibleEmployeeIds = employeeRepository.findByManagerId(actor.getId()).stream()
					.map(Employee::getId).collect(Collectors.toSet());
			visibleEmployeeIds.add(actor.getId());
			Set<Long> assignedGoalSheetIds = goalRepository.findByAssignedEmployeeId(actor.getId()).stream()
					.map(Goal::getGoalSheetId)
					.collect(Collectors.toSet());
			goalSheets = goalSheetService.getAllGoalSheets().stream()
					.filter(sheet -> ("CorporateScorecard_Assessment".equals(sheet.getTemplateCode())
								&& principal != null && principal.getName().equals(sheet.getCreatedBy()))
							|| visibleEmployeeIds.contains(sheet.getEmployeeId())
							|| actor.getId().equals(sheet.getSupervisorId())
							|| assignedGoalSheetIds.contains(sheet.getId()))
					.toList();
		}
		model.addAttribute("goalSheets", goalSheets);
		User currentUser = principal == null ? null
				: userRepository.findByUsername(principal.getName()).orElse(null);
		model.addAttribute("canCreateGoalSheet",
				goalSheetPermissionService.canCreateGoalSheet(currentUser));
		model.addAttribute("canManageGoalSheetPermissions",
				goalSheetPermissionService.canManagePermissions(currentUser));
		Set<Long> editableGoalSheetIds = goalSheets.stream()
				.filter(goalSheet -> canEditGoalSheet(goalSheet, principal))
				.map(GoalSheetDTO::getId)
				.collect(Collectors.toSet());
		model.addAttribute("editableGoalSheetIds", editableGoalSheetIds);
		return DISPLAY_GOAL_SHEET_LIST;
	}

	@GetMapping("/active")
	public ResponseEntity<List<GoalSheetDTO>> getActiveGoalSheets() {
		return ResponseEntity.ok(goalSheetService.getActiveGoalSheets());
	}

	@GetMapping("/edit/{id}")
	@Transactional(readOnly = true)
	public String editGoalSheet(@PathVariable Long id,
			@RequestParam(name = "addObjective", defaultValue = "false") boolean addObjective,
			Model model, Principal principal) {
		requireCanEditGoalSheet(id, principal);
		GoalSheetDTO goalSheet = goalSheetService.getGoalSheetById(id);
		if (goalSheet.getStatus() != ApplicationStatus.DRAFT
				&& goalSheet.getStatus() != ApplicationStatus.REVISION_REQUESTED) {
			return "redirect:/goal-sheets/view/" + id;
		}
		model.addAttribute("goalSheet", goalSheet);
		model.addAttribute("canSelectSupervisor", isAdmin(principal));
		model.addAttribute("canViewAssignedAppraiser", canViewAssignedAppraiser(goalSheet, principal));
		model.addAttribute("canSendRevisedSheetToEmployee",
				goalSheet.getStatus() == ApplicationStatus.REVISION_REQUESTED
						&& canEditGoalSheet(goalSheet, principal));
		populateGoalSheetFormOptions(model, goalSheet.getEmployeeId());
		model.addAttribute("requiresAssignedAppraiser",
				requiresAssignedAppraiser(goalSheet.getEmployeeId(), goalSheet.getTemplateCode()));
		model.addAttribute("canEditGoals", true);
		List<GoalDTO> goals = goalService.getByGoalSheetId(id);
		model.addAttribute("goals", goals);
		model.addAttribute("showNewObjectiveRow", goals.isEmpty() || addObjective);
		model.addAttribute("goalCodePreview", goalService.getNextGoalCode());
		return DISPLAY_GOAL_SHEET_FORM;
	}

	private void populateGoalSheetFormOptions(Model model, Long selectedEmployeeId) {
		model.addAttribute("performanceCycles", performanceCycleRepository.findAll());
		model.addAttribute("employeeGroups", employeeGroupService.getPerformanceGroups());
		List<DesignationGroupingDTO> activeMappings = designationGroupingService.getAll().stream()
				.filter(grouping -> Boolean.TRUE.equals(grouping.getActive()))
				.filter(grouping -> grouping.getDesignationCode() != null && !grouping.getDesignationCode().isBlank())
				.toList();
		model.addAttribute("designationGroupings", activeMappings);
		Map<String, Long> groupIdsByDesignationCode = activeMappings.stream().collect(Collectors.toMap(
				DesignationGroupingDTO::getDesignationCode,
				DesignationGroupingDTO::getEmployeeGroupId,
				(first, duplicate) -> first));
		model.addAttribute("designationGroupIdByCode", groupIdsByDesignationCode);
		List<EmployeeDTO> employees = employeeService.getAllEmployees();
		model.addAttribute("employees", employees);
		String subjectDesignation = selectedEmployeeId == null ? null
				: employeeRepository.findDesignationNameByEmployeeId(selectedEmployeeId).orElse(null);
		model.addAttribute("appraiserCandidates",
				getAppraiserCandidates(employees, selectedEmployeeId, subjectDesignation));
		model.addAttribute("supervisors", employees);
		if (selectedEmployeeId != null) {
			EmployeeDTO selectedEmployee = employeeService.getEmployeeById(selectedEmployeeId);
			model.addAttribute("selectedEmployeeGroupId",
					groupIdsByDesignationCode.get(selectedEmployee.getDesignationCode()));
			model.addAttribute("selectedDesignationCode", selectedEmployee.getDesignationCode());
		}
		model.addAttribute("ratingScales", ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc());
	}

	@GetMapping("/view/{id}")
	@Transactional(readOnly = true)
	public String viewGoalSheet(@PathVariable Long id, Model model, Principal principal) {
		requireCanViewGoalSheet(id, principal);
		log.info("View goal sheet ID: {}", id);
		GoalSheetDTO goalSheet = goalSheetService.getGoalSheetById(id);
		List<GoalDTO> goals = goalService.getByGoalSheetId(id);
		log.info("Loaded {} goal objectives for goal sheet ID {}", goals.size(), id);
		goalSheet.setGoals(goals);
		goalSheet.setTotalManualScore(goals.stream()
				.map(GoalDTO::getWeightedScore)
				.filter(score -> score != null)
				.map(BigDecimal::valueOf)
				.reduce(BigDecimal.ZERO, BigDecimal::add));
		if (goalSheet.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(goalSheet.getPerformanceCycleId())
					.ifPresent(cycle -> goalSheet.setPerformanceYear(cycle.getPerformanceYear()));
		}

		// Populate employee and supervisor details
		if (goalSheet.getEmployeeId() != null) {
			Employee employee = employeeRepository.findById(goalSheet.getEmployeeId()).orElse(null);
			if (employee != null) {
				goalSheet.setEmployeeName(employee.getEmployeeName());
				goalSheet.setEmployeeDesignation(employee.getPositionJobTitle());
				goalSheet.setDepartmentName(employee.getDepartment());
			}
		}

		if (goalSheet.getSupervisorId() != null) {
			Employee supervisor = employeeRepository.findById(goalSheet.getSupervisorId()).orElse(null);
			if (supervisor != null) {
				goalSheet.setSupervisorName(supervisor.getEmployeeName());
				goalSheet.setSupervisorDesignation(supervisor.getPositionJobTitle());
				goalSheet.setSupervisorDepartmentName(supervisor.getDepartment());
			}
		}
		populateCreatorDetails(goalSheet);

		model.addAttribute("goalSheet", goalSheet);
		model.addAttribute("financialYear", GoalSheetFinancialYear.nextFinancialYear());
		model.addAttribute("exportDate", LocalDate.now());
		model.addAttribute("goals", goals);
		model.addAttribute("goalCodePreview", goalService.getNextGoalCode());
		model.addAttribute("ratingScales", ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc());
		model.addAttribute("employees", employeeRepository.findAll());
		String subjectDesignation = goalSheet.getEmployeeId() == null ? null
				: employeeRepository.findDesignationNameByEmployeeId(goalSheet.getEmployeeId()).orElse(null);
		model.addAttribute("appraiserCandidates",
				getAppraiserCandidates(employeeService.getAllEmployees(), goalSheet.getEmployeeId(),
						subjectDesignation));
		boolean editableStatus = goalSheet.getStatus() == ApplicationStatus.DRAFT
				|| goalSheet.getStatus() == ApplicationStatus.REVISION_REQUESTED;
		boolean canEditGoals = editableStatus && canEditGoalSheet(goalSheet, principal);
		model.addAttribute("canEditGoals", canEditGoals);
		boolean canViewAssignedAppraiser = isAdmin(principal)
				|| isGoalSheetCreator(goalSheet, principal)
				|| (goalSheet.getCreatedBy() == null && canEditGoalSheet(goalSheet, principal));
		model.addAttribute("canViewAssignedAppraiser", canViewAssignedAppraiser);
		model.addAttribute("assignedAppraisers", goals.stream()
				.map(GoalDTO::getAssignedEmployeeName)
				.filter(name -> name != null && !name.isBlank())
				.distinct()
				.toList());
		Set<Long> canEditGoalIds = goals.stream()
				.filter(goal -> canEditGoalSheet(goalSheet, principal)
						&& goal.getEmployeeReviewStatus() != GoalReviewStatus.ACCEPTED
						&& (canEditGoals || (goalSheet.getStatus() == ApplicationStatus.APPROVED
								&& goal.getEmployeeReviewStatus() == GoalReviewStatus.REVISION_REQUESTED)))
				.map(GoalDTO::getId)
				.collect(Collectors.toSet());
		model.addAttribute("canEditGoalIds", canEditGoalIds);
		boolean employeeReviewStatus = goalSheet.getStatus() == ApplicationStatus.DRAFT
				|| goalSheet.getStatus() == ApplicationStatus.SUBMITTED
				|| goalSheet.getStatus() == ApplicationStatus.APPROVED;
		model.addAttribute("canReviewObjectives",
				employeeReviewStatus && isAssignedEmployee(goalSheet, principal));
		Set<Long> canRateGoalIds = goals.stream()
				.filter(goal -> canRateGoal(goalSheet, goal, principal))
				.map(GoalDTO::getId)
				.collect(Collectors.toSet());
		model.addAttribute("canRateGoalIds", canRateGoalIds);
		model.addAttribute("requiresAssignedAppraiser",
				requiresAssignedAppraiser(goalSheet.getEmployeeId(), goalSheet.getTemplateCode()));
		boolean assignedEmployee = isAssignedEmployee(goalSheet, principal);
		boolean individualGoalSheet = !"CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode());
		boolean appraisalInputsComplete = areAppraisalInputsComplete(goals);
		model.addAttribute("canSelfAssessGoals", assignedEmployee);
		model.addAttribute("canUpdateCompletion", assignedEmployee);
		model.addAttribute("canSubmitForAppraisal",
				individualGoalSheet && assignedEmployee && goalSheet.getStatus() == ApplicationStatus.ACCEPTED
						&& appraisalInputsComplete);
		model.addAttribute("showAppraisalSubmissionPrompt",
				individualGoalSheet && assignedEmployee && goalSheet.getStatus() == ApplicationStatus.ACCEPTED
						&& !appraisalInputsComplete);
		model.addAttribute("goalSheetSubmittedForAppraisal",
				individualGoalSheet && assignedEmployee && goalSheet.getStatus() == ApplicationStatus.IN_PROGRESS);
		return DISPLAY_GOAL_SHEET_VIEW;
	}

	@GetMapping("/{id}/export/pdf")
	@Transactional(readOnly = true)
	public ResponseEntity<byte[]> exportGoalSheetPdf(@PathVariable Long id, Principal principal) {
		GoalSheetDTO goalSheet = getGoalSheetForExport(id, principal);
		try {
			byte[] pdf = goalSheetExportService.createPdf(goalSheet, canViewAssignedAppraiser(goalSheet, principal));
			return ResponseEntity.ok()
					.contentType(MediaType.APPLICATION_PDF)
					.header(HttpHeaders.CONTENT_DISPOSITION,
							ContentDisposition.attachment().filename("goal-sheet-" + id + ".pdf").build().toString())
					.body(pdf);
		} catch (java.io.IOException | DocumentException e) {
			log.error("Failed to export goal sheet {} as PDF", id, e);
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not create the PDF export.", e);
		}
	}

	@GetMapping("/{id}/export/excel")
	@Transactional(readOnly = true)
	public ResponseEntity<byte[]> exportGoalSheetExcel(@PathVariable Long id, Principal principal) {
		GoalSheetDTO goalSheet = getGoalSheetForExport(id, principal);
		try {
			byte[] excel = goalSheetExportService.createExcel(goalSheet,
					canViewAssignedAppraiser(goalSheet, principal));
			return ResponseEntity.ok()
					.contentType(MediaType.parseMediaType(
							"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
					.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
							.filename("goal-sheet-" + id + ".xlsx").build().toString())
					.body(excel);
		} catch (java.io.IOException e) {
			log.error("Failed to export goal sheet {} as Excel", id, e);
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Could not create the Excel export.", e);
		}
	}

	private GoalSheetDTO getGoalSheetForExport(Long id, Principal principal) {
		requireCanViewGoalSheet(id, principal);
		GoalSheetDTO sheet = goalSheetService.getGoalSheetById(id);
		sheet.setGoals(goalService.getByGoalSheetId(id));
		sheet.setTotalManualScore(sheet.getGoals().stream()
				.map(GoalDTO::getWeightedScore)
				.filter(score -> score != null)
				.map(BigDecimal::valueOf)
				.reduce(BigDecimal.ZERO, BigDecimal::add));
		if (sheet.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(sheet.getPerformanceCycleId())
					.ifPresent(cycle -> sheet.setPerformanceYear(cycle.getPerformanceYear()));
		}
		if (sheet.getEmployeeId() != null) {
			employeeRepository.findById(sheet.getEmployeeId()).ifPresent(employee -> {
				sheet.setEmployeeName(employee.getEmployeeName());
				sheet.setEmployeeDesignation(employee.getPositionJobTitle());
				sheet.setDepartmentName(employee.getDepartment());
			});
		}
		if (sheet.getSupervisorId() != null) {
			employeeRepository.findById(sheet.getSupervisorId()).ifPresent(supervisor -> {
				sheet.setSupervisorName(supervisor.getEmployeeName());
				sheet.setSupervisorDesignation(supervisor.getPositionJobTitle());
				sheet.setSupervisorDepartmentName(supervisor.getDepartment());
			});
		}
		populateCreatorDetails(sheet);
		return sheet;
	}

	private void populateCreatorDetails(GoalSheetDTO goalSheet) {
		if (goalSheet.getCreatedBy() == null || goalSheet.getCreatedBy().isBlank()) {
			return;
		}

		Employee creator = findGoalSheetCreator(goalSheet.getCreatedBy());
		if (creator != null) {
			goalSheet.setCreatorName(creator.getEmployeeName());
			goalSheet.setCreatorDesignation(creator.getPositionJobTitle());
			goalSheet.setCreatorDepartmentName(creator.getDepartment());
		}
	}

	private boolean canViewAssignedAppraiser(GoalSheetDTO goalSheet, Principal principal) {
		return isAdmin(principal)
				|| isGoalSheetCreator(goalSheet, principal)
				|| (goalSheet.getCreatedBy() == null && canEditGoalSheet(goalSheet, principal));
	}

	@PostMapping("/view/{id}/goals/{goalId}/rating")
	public String rateGoal(@PathVariable Long id, @PathVariable Long goalId,
			@RequestParam Long ratingScaleId, Principal principal, RedirectAttributes redirectAttributes) {
		GoalSheetDTO sheet = getGoalSheet(id);
		GoalDTO goal = goalService.getGoalById(goalId);
		if (!id.equals(goal.getGoalSheetId()) || !canRateGoal(sheet, goal, principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"You are not assigned to rate this goal.");
		}
		try {
			goalService.updateGoalRating(id, goalId, ratingScaleId);
			redirectAttributes.addFlashAttribute("successMessage", "Goal rating saved.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@PostMapping("/view/{id}/goals/{goalId}/self-assessment")
	public String selfAssessGoal(@PathVariable Long id, @PathVariable Long goalId,
			@RequestParam Long ratingScaleId, @RequestParam(required = false) String feedback,
			Principal principal, RedirectAttributes redirectAttributes) {
		GoalSheetDTO sheet = getGoalSheet(id);
		GoalDTO goal = goalService.getGoalById(goalId);
		if (!id.equals(goal.getGoalSheetId()) || !isAssignedEmployee(sheet, principal)
				|| !isObjectiveTrackingOpen(sheet, goal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Self-assessment is available to the assigned employee after accepting this objective.");
		}
		try {
			goalService.updateGoalSelfAssessment(id, goalId, ratingScaleId, feedback);
			redirectAttributes.addFlashAttribute("successMessage", "Goal self-assessment saved.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@PostMapping("/view/{id}/submit-for-appraisal")
	public String submitForAppraisal(@PathVariable Long id, Principal principal,
			RedirectAttributes redirectAttributes) {
		if (!isAssignedEmployee(getGoalSheet(id), principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the assigned employee can submit this goal sheet for appraisal.");
		}
		try {
			goalService.submitGoalSheetForAppraisal(id);
			redirectAttributes.addFlashAttribute("successMessage",
					"Goal sheet submitted to the appraiser.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@PostMapping("/view/{id}/goals/{goalId}/accept")
	public String acceptGoalObjective(@PathVariable Long id, @PathVariable Long goalId,
			Principal principal, RedirectAttributes redirectAttributes) {
		if (!isAssignedEmployee(getGoalSheet(id), principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the employee assigned to this goal sheet can accept objectives.");
		}
		try {
			goalService.acceptGoalObjective(id, goalId);
			redirectAttributes.addFlashAttribute("successMessage", "Objective accepted and locked.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@PostMapping("/view/{id}/goals/{goalId}/request-revision")
	public String requestGoalObjectiveRevision(@PathVariable Long id, @PathVariable Long goalId,
			@RequestParam String comments, Principal principal, RedirectAttributes redirectAttributes) {
		if (!isAssignedEmployee(getGoalSheet(id), principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the employee assigned to this goal sheet can return objectives.");
		}
		try {
			goalService.requestGoalObjectiveRevision(id, goalId, comments);
			redirectAttributes.addFlashAttribute("successMessage", "Objective returned to the supervisor for revision.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@PostMapping("/view/{id}/goals/add")
	public String addGoalSheetGoal(@PathVariable Long id, @ModelAttribute GoalDTO goal,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireCanEditGoalSheet(id, principal);
		try {
			goal.setId(null);
			goalService.saveGoalSheetGoal(id, goal);
			redirectAttributes.addFlashAttribute("successMessage", "Goal objective added.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/edit/" + id + "?tab=goals";
	}

	@PostMapping("/edit/{id}/cascade")
	public String cascadeGoalSheet(@PathVariable Long id, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireSupervisorActor(id, principal);
		try {
			int created = goalSheetService.cascadeToDirectReports(id);
			redirectAttributes.addFlashAttribute("successMessage",
					"Goal sheet cascaded to " + created + " direct report(s).");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/edit/" + id + "?tab=goals";
	}

	@PostMapping("/view/{id}/goals/{goalId}")
	public String updateGoalSheetGoal(@PathVariable Long id, @PathVariable Long goalId,
			@ModelAttribute GoalDTO goal, Principal principal, RedirectAttributes redirectAttributes) {
		requireCanEditGoalSheet(id, principal);
		try {
			goal.setId(goalId);
			goalService.saveGoalSheetGoal(id, goal);
			redirectAttributes.addFlashAttribute("successMessage", "Goal objective saved.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@PostMapping("/view/{id}/goals/{goalId}/completion")
	public String updateGoalCompletion(@PathVariable Long id, @PathVariable Long goalId,
			@RequestParam Double completionPercentage, Principal principal, RedirectAttributes redirectAttributes) {
		requireCanUpdateCompletion(id, goalId, principal);
		try {
			goalService.updateGoalCompletion(id, goalId, completionPercentage);
			redirectAttributes.addFlashAttribute("successMessage", "Completion updated.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@GetMapping("/code/{sheetCode}")
	public ResponseEntity<GoalSheetDTO> getGoalSheetByCode(@PathVariable String sheetCode) {
		return ResponseEntity.ok(goalSheetService.getGoalSheetByCode(sheetCode));
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<GoalSheetDTO>> getByEmployeeId(@PathVariable Long employeeId) {
		return ResponseEntity.ok(goalSheetService.getByEmployeeId(employeeId));
	}

	@GetMapping("/supervisor/{supervisorId}")
	public ResponseEntity<List<GoalSheetDTO>> getBySupervisorId(@PathVariable Long supervisorId) {
		return ResponseEntity.ok(goalSheetService.getBySupervisorId(supervisorId));
	}

	@GetMapping("/cycle/{performanceCycleId}")
	public ResponseEntity<List<GoalSheetDTO>> getByPerformanceCycleId(@PathVariable Long performanceCycleId) {
		return ResponseEntity.ok(goalSheetService.getByPerformanceCycleId(performanceCycleId));
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<List<GoalSheetDTO>> getByStatus(@PathVariable ApplicationStatus status) {
		return ResponseEntity.ok(goalSheetService.getByStatus(status));
	}

	@PutMapping("/{id}")
	public ResponseEntity<GoalSheetDTO> updateGoalSheet(@PathVariable Long id, @RequestBody GoalSheetDTO dto,
			Principal principal) {
		log.info("Request to update goal sheet ID: {}", id);
		requireCanEditGoalSheet(id, principal);
		return ResponseEntity.ok(goalSheetService.updateGoalSheet(id, dto));
	}

	@PatchMapping("/{id}/submit")
	public ResponseEntity<Void> submitGoalSheet(@PathVariable Long id, Principal principal) {
		log.info("Request to submit goal sheet ID: {}", id);
		requireEmployeeActor(id, principal);
		goalSheetService.submitGoalSheet(id);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/submit")
	public String submitGoalSheetFromList(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
		try {
			requireEmployeeActor(id, principal);
			goalSheetService.submitGoalSheet(id);
			redirectAttributes.addFlashAttribute("successMessage", "Goal sheet submitted for supervisor review.");
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/all";
	}

	@PostMapping("/edit/{id}/submit")
	public String resubmitGoalSheetFromEdit(@PathVariable Long id, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireCanEditGoalSheet(id, principal);
		try {
			goalSheetService.sendRevisedGoalSheetToEmployee(id);
			redirectAttributes.addFlashAttribute("successMessage", "Revised goal sheet sent to the employee for review.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
			return "redirect:/goal-sheets/edit/" + id + "?tab=goals";
		}
		return "redirect:/goal-sheets/all";
	}

	@PostMapping("/edit/{id}/save-draft")
	public String saveGoalSheetDraft(@PathVariable Long id, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireCanEditGoalSheet(id, principal);
		GoalSheetDTO goalSheet = goalSheetService.getGoalSheetById(id);
		if (goalSheet.getStatus() != ApplicationStatus.DRAFT
				&& goalSheet.getStatus() != ApplicationStatus.REVISION_REQUESTED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Only a draft or returned goal sheet can be saved as a draft.");
		}
		goalSheetService.saveGoalSheetDraft(id);
		redirectAttributes.addFlashAttribute("successMessage", "Goal sheet saved as draft.");
		return "redirect:/goal-sheets/edit/" + id + "?tab=goals";
	}

	@PatchMapping("/{id}/approve")
	public ResponseEntity<Void> approveGoalSheet(@PathVariable Long id, @RequestParam String comments, Principal principal) {
		log.info("Request to approve goal sheet ID: {}", id);
		requireSupervisorActor(id, principal);
		goalSheetService.approveGoalSheet(id, comments);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/approve")
	public String approveGoalSheetFromList(@PathVariable Long id, Principal principal,
			@RequestParam(name = "comments", required = false) String comments, RedirectAttributes redirectAttributes) {
		try {
			requireSupervisorActor(id, principal);
			goalSheetService.approveGoalSheet(id, comments);
			redirectAttributes.addFlashAttribute("successMessage", "Goal sheet approved.");
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/all";
	}

	@PatchMapping("/{id}/request-revision")
	public ResponseEntity<Void> requestRevision(@PathVariable Long id, @RequestParam String comments, Principal principal) {
		log.info("Request to revision for goal sheet ID: {}", id);
		requireGoalSheetParticipant(id, principal);
		requestRevisionForActor(id, comments, principal);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/request-revision")
	public String requestRevisionFromList(@PathVariable Long id, Principal principal,
			@RequestParam(name = "comments", required = false) String comments, RedirectAttributes redirectAttributes) {
		try {
			requireGoalSheetParticipant(id, principal);
			requestRevisionForActor(id, comments, principal);
			redirectAttributes.addFlashAttribute("successMessage", "Revision requested and justification recorded.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/all";
	}

	@PatchMapping("/{id}/accept")
	public ResponseEntity<Void> acceptGoalSheet(@PathVariable Long id, Principal principal) {
		throw new ResponseStatusException(HttpStatus.CONFLICT,
				"Accept each objective individually from the goal sheet.");
	}

	@PostMapping("/{id}/accept")
	public String acceptGoalSheetFromList(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
		redirectAttributes.addFlashAttribute("error",
				"Accept each objective individually from the goal sheet.");
		return "redirect:/goal-sheets/all";
	}

	@PatchMapping("/{id}/extend-deadline")
	public ResponseEntity<Void> extendDeadline(@PathVariable Long id, @RequestParam String newDeadline, Principal principal) {
		log.info("Request to extend deadline for goal sheet ID: {}", id);
		requireSupervisorActor(id, principal);
		goalSheetService.extendDeadline(id, newDeadline);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/deactivate")
	public ResponseEntity<Void> deactivateGoalSheet(@PathVariable Long id) {
		log.info("Request to deactivate goal sheet ID: {}", id);
		goalSheetService.deactivateGoalSheet(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activateGoalSheet(@PathVariable Long id) {
		log.info("Request to activate goal sheet ID: {}", id);
		goalSheetService.activateGoalSheet(id);
		return ResponseEntity.noContent().build();
	}

	private boolean isAdmin(Principal principal) {
		return principal != null && userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "APPROVER".equalsIgnoreCase(role) || "ROLE_APPROVER".equalsIgnoreCase(role)
						|| "HR_ADMIN".equalsIgnoreCase(role) || "ROLE_HR_ADMIN".equalsIgnoreCase(role)
						|| "HR_ADMINISTRATOR".equalsIgnoreCase(role)
						|| "ROLE_HR_ADMINISTRATOR".equalsIgnoreCase(role));
	}

	private Employee getCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to manage goal sheets.");
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		String username = principal.getName();
		Employee employee = username == null || username.isBlank() ? null
				: employeeRepository.findByEmployeeCodeIgnoreCase(username.trim()).orElse(null);
		if (employee == null && user.getEmailAddress() != null && !user.getEmailAddress().isBlank()) {
			employee = employeeRepository.findByEmailIgnoreCase(user.getEmailAddress().trim()).orElse(null);
		}
		if (employee != null) {
			return employee;
		}
		String message = user.getEmailAddress() == null || user.getEmailAddress().isBlank()
				? "Your account is not linked to an employee profile."
				: "No employee profile matches your account.";
		throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
	}

	private GoalSheetDTO getGoalSheet(Long id) {
		return goalSheetService.getGoalSheetById(id);
	}

	private void requireEmployeeActor(Long id, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
		if (!actor.getId().equals(getGoalSheet(id).getEmployeeId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the assigned employee can perform this action.");
		}
	}

	private boolean canEditGoalSheet(GoalSheetDTO goalSheet, Principal principal) {
		if (isAdmin(principal)) {
			return true;
		}
		Employee actor = getCurrentEmployee(principal);
		if (actor.getId().equals(goalSheet.getSupervisorId())) {
			return true;
		}
		if (goalSheet.getEmployeeId() == null) {
			return false;
		}
		return employeeRepository.findById(goalSheet.getEmployeeId())
				.map(employee -> employee.getManager() != null
						&& actor.getId().equals(employee.getManager().getId()))
				.orElse(false);
	}

	private boolean isAssignedEmployee(GoalSheetDTO goalSheet, Principal principal) {
		if (principal == null) {
			return false;
		}
		return userRepository.findByUsername(principal.getName())
				.map(User::getEmailAddress)
				.filter(email -> email != null && !email.isBlank())
				.flatMap(email -> employeeRepository.findByEmailIgnoreCase(email.trim()))
				.map(employee -> employee.getId().equals(goalSheet.getEmployeeId()))
				.orElse(false);
	}

	private boolean areAppraisalInputsComplete(List<GoalDTO> goals) {
		return !goals.isEmpty() && goals.stream().allMatch(goal ->
				goal.getEmployeeReviewStatus() == GoalReviewStatus.ACCEPTED
						&& goal.getEmployeeCompletionSavedAt() != null
						&& goal.getSelfRatingScaleId() != null);
	}

	private Employee findGoalSheetCreator(String createdBy) {
		if (createdBy == null || createdBy.isBlank()) {
			return null;
		}
		String creatorLogin = createdBy.trim();
		Employee creator = employeeRepository.findByEmployeeCodeIgnoreCase(creatorLogin).orElse(null);
		if (creator != null) {
			return creator;
		}
		return userRepository.findByUsername(creatorLogin)
				.map(User::getEmailAddress)
				.filter(email -> email != null && !email.isBlank())
				.flatMap(email -> employeeRepository.findByEmailIgnoreCase(email.trim()))
				.orElse(null);
	}

	private boolean isGoalSheetCreator(GoalSheetDTO goalSheet, Principal principal) {
		if (principal == null || goalSheet.getCreatedBy() == null || goalSheet.getCreatedBy().isBlank()) {
			return false;
		}
		if (principal.getName().equalsIgnoreCase(goalSheet.getCreatedBy().trim())) {
			return true;
		}
		Employee creator = findGoalSheetCreator(goalSheet.getCreatedBy());
		return creator != null && creator.getId() != null
				&& creator.getId().equals(getCurrentEmployee(principal).getId());
	}

	private void requireCanUpdateCompletion(Long id, Long goalId, Principal principal) {
		GoalSheetDTO goalSheet = getGoalSheet(id);
		GoalDTO goal = goalService.getGoalById(goalId);
		if (!id.equals(goal.getGoalSheetId()) || !isObjectiveTrackingOpen(goalSheet, goal)
				|| !isAssignedEmployee(goalSheet, principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Completion can be updated by the assigned employee after accepting this objective.");
		}
	}

	private boolean isObjectiveTrackingOpen(GoalSheetDTO sheet, GoalDTO goal) {
		boolean trackingStatus = sheet.getStatus() == ApplicationStatus.DRAFT
				|| sheet.getStatus() == ApplicationStatus.SUBMITTED
				|| sheet.getStatus() == ApplicationStatus.APPROVED
				|| sheet.getStatus() == ApplicationStatus.ACCEPTED
				|| sheet.getStatus() == ApplicationStatus.IN_PROGRESS;
		return trackingStatus && goal.getEmployeeReviewStatus() == GoalReviewStatus.ACCEPTED;
	}

	private void requireSupervisorActor(Long id, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
		GoalSheetDTO goalSheet = getGoalSheet(id);
		if (actor.getId().equals(goalSheet.getSupervisorId())) {
			return;
		}
		if (goalSheet.getEmployeeId() == null) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the assigned supervisor can perform this action.");
		}
		Employee employee = employeeRepository.findById(goalSheet.getEmployeeId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found."));
		if (employee.getManager() == null || !actor.getId().equals(employee.getManager().getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the employee's direct supervisor can perform this action.");
		}
	}

	private void requireGoalSheetParticipant(Long id, Principal principal) {
		Employee actor = getCurrentEmployee(principal);
		GoalSheetDTO goalSheet = getGoalSheet(id);
		if (actor.getId().equals(goalSheet.getEmployeeId())) {
			return;
		}
		if (goalSheet.getEmployeeId() == null) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the assigned supervisor can perform this action.");
		}
		Employee employee = employeeRepository.findById(goalSheet.getEmployeeId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found."));
		if (employee.getManager() == null || !actor.getId().equals(employee.getManager().getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the employee or their direct supervisor can request a revision.");
		}
	}

	private void requestRevisionForActor(Long id, String comments, Principal principal) {
		if (getCurrentEmployee(principal).getId().equals(getGoalSheet(id).getEmployeeId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Return individual objectives from the goal sheet instead of returning the entire sheet.");
		}
		goalSheetService.requestRevision(id, comments);
	}

	private void requireCanEditGoalSheet(Long id, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		GoalSheetDTO goalSheet = getGoalSheet(id);
		if (canEditGoalSheet(goalSheet, principal)) {
			return;
		}
		throw new ResponseStatusException(HttpStatus.FORBIDDEN,
				"Only the supervisor or an administrator can edit this goal sheet.");
	}

	private void requireCanViewGoalSheet(Long id, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
		GoalSheetDTO goalSheet = getGoalSheet(id);
		if (actor.getId().equals(goalSheet.getEmployeeId())
				|| actor.getId().equals(goalSheet.getSupervisorId())) {
			return;
		}
		if (isGoalSheetCreator(goalSheet, principal)) {
			return;
		}
		if (goalService.getByGoalSheetId(id).stream()
				.anyMatch(goal -> actor.getId().equals(goal.getAssignedEmployeeId()))) {
			return;
		}
		if (goalSheet.getEmployeeId() == null) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not allowed to view this goal sheet.");
		}
		Employee employee = employeeRepository.findById(goalSheet.getEmployeeId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found."));
		if (employee.getManager() == null || !actor.getId().equals(employee.getManager().getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not allowed to view this goal sheet.");
		}
	}

	private void requireCanCreateGoalSheet(Principal principal) {
		User user = principal == null ? null : userRepository.findByUsername(principal.getName()).orElse(null);
		if (!goalSheetPermissionService.canCreateGoalSheet(user)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Your role is not authorized to create goal sheets. Contact HR administration.");
		}
	}

	private void requireCanAssignToEmployee(Long employeeId, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
		Employee subject = employeeRepository.findById(employeeId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found."));
		if (subject.getManager() == null || !actor.getId().equals(subject.getManager().getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Authorized goal-sheet creators may assign sheets to their direct reports.");
		}
	}

	private boolean requiresAssignedAppraiser(Long employeeId, String templateCode) {
		return "CorporateScorecard_Assessment".equals(templateCode)
				|| employeeId != null && employeeRepository.findDesignationNameByEmployeeId(employeeId)
				.map(GoalAppraiserEligibility::requiresAssignedAppraiser)
				.orElse(false);
	}

	private List<EmployeeDTO> getAppraiserCandidates(List<EmployeeDTO> employees, Long subjectEmployeeId,
			String subjectDesignation) {
		return employees.stream()
				.filter(employee -> employee.getId() != null && !employee.getId().equals(subjectEmployeeId))
				.filter(employee -> GoalAppraiserEligibility.isEligible(
						employeeRepository.findDesignationNameByEmployeeId(employee.getId()).orElse(null),
						subjectDesignation))
				.toList();
	}

	private boolean canRateGoal(GoalSheetDTO sheet, GoalDTO goal, Principal principal) {
		boolean corporateScorecard = "CorporateScorecard_Assessment".equals(sheet.getTemplateCode());
		if (corporateScorecard) {
			if (sheet.getStatus() != ApplicationStatus.ACCEPTED
					&& sheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
				return false;
			}
		} else if (sheet.getStatus() != ApplicationStatus.IN_PROGRESS
				|| goal.getEmployeeReviewStatus() != GoalReviewStatus.ACCEPTED
				|| goal.getEmployeeCompletionSavedAt() == null || goal.getSelfRatingScaleId() == null) {
			return false;
		}
		if (requiresAssignedAppraiser(sheet.getEmployeeId(), sheet.getTemplateCode())) {
			if (goal.getAssignedEmployeeId() == null || principal == null) {
				return false;
			}
			return userRepository.findByUsername(principal.getName())
					.map(User::getEmailAddress)
					.filter(email -> email != null && !email.isBlank())
					.flatMap(email -> employeeRepository.findByEmailIgnoreCase(email.trim()))
					.map(Employee::getId)
					.map(goal.getAssignedEmployeeId()::equals)
					.orElse(false);
		}
		if (isAdmin(principal) || isGoalSheetCreator(sheet, principal)) {
			return true;
		}
		return findGoalSheetCreator(sheet.getCreatedBy()) == null && isSupervisorOfSheet(sheet, principal);
	}

	private boolean isSupervisorOfSheet(GoalSheetDTO sheet, Principal principal) {
		if (principal == null) {
			return false;
		}
		Employee actor = getCurrentEmployee(principal);
		if (actor.getId().equals(sheet.getSupervisorId())) {
			return true;
		}
		if (sheet.getEmployeeId() == null) {
			return false;
		}
		return employeeRepository.findById(sheet.getEmployeeId())
				.map(Employee::getManager)
				.map(Employee::getId)
				.map(actor.getId()::equals)
				.orElse(false);
	}
}
