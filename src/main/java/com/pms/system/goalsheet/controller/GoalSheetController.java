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
import com.pms.system.enums.KpiStatus;
import com.pms.system.employee.EmployeeIdentityResolver;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.goalsheet.GoalSheetFinancialYear;
import com.pms.system.goalsheet.GoalSheetApprovalPolicy;
import com.pms.system.goalsheet.GoalSheetWeightageValidator;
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
		List<GoalSheetDTO> goalSheets = filterVisibleGoalSheets(goalSheetService.getAllGoalSheets(), principal);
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
	public ResponseEntity<List<GoalSheetDTO>> getActiveGoalSheets(Principal principal) {
		return ResponseEntity.ok(filterVisibleGoalSheets(goalSheetService.getActiveGoalSheets(), principal));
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
		model.addAttribute("canSubmitCorporateScorecardForApproval",
				"CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode())
						&& canSubmitCorporateScorecard(goalSheet, principal));
		if ("CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode())) {
			addCorporateScorecardWeightageStatus(model, id);
		}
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

	private void addCorporateScorecardWeightageStatus(Model model, Long goalSheetId) {
		List<Goal> activeGoals = GoalSheetWeightageValidator.activeGoals(
				goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(goalSheetId));
		BigDecimal total = BigDecimal.ZERO;
		boolean valuesValid = !activeGoals.isEmpty();
		for (Goal goal : activeGoals) {
			Double weightage = goal.getWeightage();
			if (weightage == null || !Double.isFinite(weightage)) {
				valuesValid = false;
				continue;
			}
			total = total.add(BigDecimal.valueOf(weightage));
			if (weightage < 0 || weightage > 100) {
				valuesValid = false;
			}
		}
		boolean complete = valuesValid && total.compareTo(BigDecimal.valueOf(100)) == 0;
		model.addAttribute("corporateScorecardWeightageTotal",
				total.stripTrailingZeros().toPlainString());
		model.addAttribute("corporateScorecardWeightageValuesValid", valuesValid);
		model.addAttribute("corporateScorecardActiveGoalCount", activeGoals.size());
		model.addAttribute("corporateScorecardWeightageComplete", complete);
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
		model.addAttribute("bscPerspectives", goalService.getActiveBscPerspectives());
	}

	@GetMapping("/view/{id}")
	@Transactional(readOnly = true)
	public String viewGoalSheet(@PathVariable Long id, Model model, Principal principal) {
		requireCanViewGoalSheet(id, principal);
		log.info("View goal sheet ID: {}", id);
		GoalSheetDTO goalSheet = goalSheetService.getGoalSheetById(id);
		List<GoalDTO> allGoals = goalService.getByGoalSheetId(id);
		List<GoalDTO> goals = goalsVisibleToAssignedAppraiser(goalSheet, allGoals, principal);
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
		populateApproverDetails(goalSheet);

		model.addAttribute("goalSheet", goalSheet);
		model.addAttribute("financialYear", GoalSheetFinancialYear.nextFinancialYear());
		model.addAttribute("exportDate", LocalDate.now());
		model.addAttribute("goals", goals);
		model.addAttribute("goalCodePreview", goalService.getNextGoalCode());
		model.addAttribute("ratingScales", ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc());
		model.addAttribute("bscPerspectives", goalService.getActiveBscPerspectives());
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
		boolean corporateScorecard = "CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode());
		model.addAttribute("canSubmitCorporateScorecardForApproval",
				corporateScorecard
						&& (goalSheet.getStatus() == ApplicationStatus.DRAFT
								|| goalSheet.getStatus() == ApplicationStatus.REVISION_REQUESTED)
						&& canSubmitCorporateScorecard(goalSheet, principal));
		model.addAttribute("canApproveCorporateScorecard",
				corporateScorecard && goalSheet.getStatus() == ApplicationStatus.SUBMITTED
						&& canApproveGoalSheet(goalSheet, principal));
		boolean corporateResultsOpen = goalSheet.getCorporateResultsSubmittedAt() == null
				&& goalSheet.getCorporateResultsApprovedAt() == null;
		model.addAttribute("canSubmitCorporateResults",
				corporateScorecard && corporateResultsOpen
						&& (goalSheet.getStatus() == ApplicationStatus.ACCEPTED
								|| goalSheet.getStatus() == ApplicationStatus.IN_PROGRESS)
						&& canSubmitCorporateScorecard(goalSheet, principal));
		model.addAttribute("canApproveCorporateResults",
				corporateScorecard && goalSheet.getCorporateResultsSubmittedAt() != null
						&& goalSheet.getCorporateResultsApprovedAt() == null
						&& canApproveGoalSheet(goalSheet, principal));
		model.addAttribute("canReopenCorporateScorecard",
				corporateScorecard && goalSheet.getApprovedAt() != null
						&& (goalSheet.getStatus() == ApplicationStatus.APPROVED
								|| goalSheet.getStatus() == ApplicationStatus.ACCEPTED
								|| goalSheet.getStatus() == ApplicationStatus.IN_PROGRESS
								|| goalSheet.getStatus() == ApplicationStatus.COMPLETED)
						&& canApproveGoalSheet(goalSheet, principal));
		model.addAttribute("canUpdateCorporateResultGoalIds", goals.stream()
				.filter(goal -> canUpdateCorporateResult(goalSheet, goal, principal))
				.map(GoalDTO::getId)
				.collect(Collectors.toSet()));
		model.addAttribute("canEnterCorporateScoreGoalIds", goals.stream()
				.filter(goal -> corporateScorecard && canRateGoal(goalSheet, goal, principal))
				.map(GoalDTO::getId)
				.collect(Collectors.toSet()));
		Set<Long> canRateGoalIds = goals.stream()
				.filter(goal -> canRateGoal(goalSheet, goal, principal))
				.map(GoalDTO::getId)
				.collect(Collectors.toSet());
		model.addAttribute("canRateGoalIds", canRateGoalIds);
		model.addAttribute("requiresAssignedAppraiser",
				requiresAssignedAppraiser(goalSheet.getEmployeeId(), goalSheet.getTemplateCode()));
		boolean individualGoalSheet = !"CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode());
		boolean assignedAppraiserSheet = individualGoalSheet
				&& requiresAssignedAppraiser(goalSheet.getEmployeeId(), goalSheet.getTemplateCode());
		model.addAttribute("canApproveFinalAppraisal",
				assignedAppraiserSheet && (goalSheet.getStatus() == ApplicationStatus.ACCEPTED
						|| goalSheet.getStatus() == ApplicationStatus.IN_PROGRESS)
						&& !goals.isEmpty()
						&& goals.stream().allMatch(goal -> goal.getAssignedEmployeeId() != null
								&& goal.getRatingScaleId() != null)
						&& (isAdmin(principal) || isGoalSheetCreator(goalSheet, principal)));
		model.addAttribute("appraisalFinalized",
				assignedAppraiserSheet && goalSheet.getStatus() == ApplicationStatus.COMPLETED);
		boolean assignedEmployee = isAssignedEmployee(goalSheet, principal);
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

	@GetMapping("/{id}/export/word")
	@Transactional(readOnly = true)
	public ResponseEntity<byte[]> exportGoalSheetWord(@PathVariable Long id, Principal principal) {
		GoalSheetDTO goalSheet = getGoalSheetForExport(id, principal);
		try {
			byte[] word = goalSheetExportService.createWord(goalSheet,
					canViewAssignedAppraiser(goalSheet, principal));
			return ResponseEntity.ok()
					.contentType(MediaType.parseMediaType(
							"application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
					.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
							.filename("goal-sheet-" + id + ".docx").build().toString())
					.body(word);
		} catch (java.io.IOException e) {
			log.error("Failed to export goal sheet {} as Word", id, e);
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Could not create the Word export.", e);
		}
	}

	private GoalSheetDTO getGoalSheetForExport(Long id, Principal principal) {
		requireCanViewGoalSheet(id, principal);
		GoalSheetDTO sheet = goalSheetService.getGoalSheetById(id);
		sheet.setGoals(goalsVisibleToAssignedAppraiser(
				sheet, goalService.getByGoalSheetId(id), principal));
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

	private void populateApproverDetails(GoalSheetDTO goalSheet) {
		if (goalSheet.getApprovedBy() == null || goalSheet.getApprovedBy().isBlank()) {
			return;
		}

		String approverLogin = goalSheet.getApprovedBy().trim();
		User approverUser = userRepository.findByUsername(approverLogin).orElse(null);
		Employee approver = EmployeeIdentityResolver
				.resolve(employeeRepository, approverLogin,
						approverUser == null ? null : approverUser.getEmailAddress())
				.orElse(null);
		if (approver != null) {
			goalSheet.setApproverName(approver.getEmployeeName() == null || approver.getEmployeeName().isBlank()
					? approverLogin
					: approver.getEmployeeName());
			goalSheet.setApproverDesignation(approver.getPositionJobTitle());
			goalSheet.setApproverDepartmentName(approver.getDepartment());
			return;
		}

		String userName = approverUser == null ? null
				: java.util.stream.Stream.of(approverUser.getFirstname(), approverUser.getMiddlename(),
						approverUser.getLastname())
						.filter(name -> name != null && !name.isBlank())
						.collect(Collectors.joining(" "));
		goalSheet.setApproverName(userName == null || userName.isBlank() ? approverLogin : userName);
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

	@PostMapping("/view/{id}/appraisal/approve")
	public String approveFinalAppraisal(@PathVariable Long id, Principal principal,
			RedirectAttributes redirectAttributes) {
		GoalSheetDTO sheet = getGoalSheet(id);
		if (!isAdmin(principal) && !isGoalSheetCreator(sheet, principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the goal sheet creator can approve the completed appraisal.");
		}
		try {
			goalSheetService.approveFinalAppraisal(id);
			redirectAttributes.addFlashAttribute("successMessage",
					"All appraiser ratings have been approved by the goal sheet creator.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@PostMapping("/view/{id}/goals/{goalId}/result")
	public String updateCorporateGoalResult(@PathVariable Long id, @PathVariable Long goalId,
			@RequestParam(required = false) String actualValue,
			@RequestParam(required = false) String evidence,
			@RequestParam(required = false) BigDecimal manualScore,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireCanUpdateCorporateGoalResult(id, goalId, principal);
		try {
			goalService.updateCorporateGoalResult(id, goalId, actualValue, evidence, manualScore);
			redirectAttributes.addFlashAttribute("successMessage", "Corporate KPI update saved.");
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
			redirectAttributes.addFlashAttribute("successMessage", "Goal objective saved.");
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
			@RequestParam Double completionPercentage,
			@RequestParam(required = false) String completionComment,
			@RequestParam(required = false) String completionEvidence,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireCanUpdateCompletion(id, goalId, principal);
		try {
			goalService.updateGoalCompletion(id, goalId, completionPercentage,
					completionComment, completionEvidence);
			redirectAttributes.addFlashAttribute("successMessage", "Completion updated.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@GetMapping("/code/{sheetCode}")
	public ResponseEntity<GoalSheetDTO> getGoalSheetByCode(@PathVariable String sheetCode, Principal principal) {
		GoalSheetDTO goalSheet = goalSheetService.getGoalSheetByCode(sheetCode);
		requireCanViewGoalSheet(goalSheet.getId(), principal);
		return ResponseEntity.ok(goalSheet);
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<GoalSheetDTO>> getByEmployeeId(@PathVariable Long employeeId, Principal principal) {
		return ResponseEntity.ok(filterVisibleGoalSheets(goalSheetService.getByEmployeeId(employeeId), principal));
	}

	@GetMapping("/supervisor/{supervisorId}")
	public ResponseEntity<List<GoalSheetDTO>> getBySupervisorId(@PathVariable Long supervisorId, Principal principal) {
		return ResponseEntity.ok(filterVisibleGoalSheets(goalSheetService.getBySupervisorId(supervisorId), principal));
	}

	@GetMapping("/cycle/{performanceCycleId}")
	public ResponseEntity<List<GoalSheetDTO>> getByPerformanceCycleId(@PathVariable Long performanceCycleId,
			Principal principal) {
		return ResponseEntity.ok(
				filterVisibleGoalSheets(goalSheetService.getByPerformanceCycleId(performanceCycleId), principal));
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<List<GoalSheetDTO>> getByStatus(@PathVariable ApplicationStatus status, Principal principal) {
		return ResponseEntity.ok(filterVisibleGoalSheets(goalSheetService.getByStatus(status), principal));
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
		requireGoalSheetSubmitter(id, principal);
		goalSheetService.submitGoalSheet(id);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/submit")
	public String submitGoalSheetFromList(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
		try {
			GoalSheetDTO sheet = getGoalSheet(id);
			requireGoalSheetSubmitter(sheet, id, principal);
			goalSheetService.submitGoalSheet(id);
			redirectAttributes.addFlashAttribute("successMessage",
					"CorporateScorecard_Assessment".equals(sheet.getTemplateCode())
							? "Corporate Scorecard submitted for Board approval."
							: "Goal sheet submitted for supervisor review.");
		} catch (IllegalArgumentException | IllegalStateException e) {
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

	@PostMapping("/edit/{id}/submit-for-board")
	public String submitCorporateScorecardFromEdit(@PathVariable Long id, Principal principal,
			RedirectAttributes redirectAttributes) {
		GoalSheetDTO goalSheet = getGoalSheet(id);
		if (!"CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Only Corporate Scorecards can be submitted directly to the Board.");
		}
		requireGoalSheetSubmitter(goalSheet, id, principal);
		try {
			goalSheetService.submitGoalSheet(id);
			redirectAttributes.addFlashAttribute("successMessage",
					"Corporate Scorecard submitted for Board approval.");
			return "redirect:/goal-sheets/view/" + id;
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
			return "redirect:/goal-sheets/edit/" + id + "?tab=goals";
		}
	}

	@PatchMapping("/{id}/approve")
	public ResponseEntity<Void> approveGoalSheet(@PathVariable Long id, @RequestParam String comments, Principal principal) {
		log.info("Request to approve goal sheet ID: {}", id);
		requireGoalSheetApprover(id, principal);
		goalSheetService.approveGoalSheet(id, comments);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/approve")
	public String approveGoalSheetFromList(@PathVariable Long id, Principal principal,
			@RequestParam(name = "comments", required = false) String comments, RedirectAttributes redirectAttributes) {
		try {
			requireGoalSheetApprover(id, principal);
			goalSheetService.approveGoalSheet(id, comments);
			redirectAttributes.addFlashAttribute("successMessage", "Goal sheet approved.");
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/all";
	}

	@PatchMapping("/{id}/results/submit")
	public ResponseEntity<Void> submitCorporateScorecardResults(@PathVariable Long id, Principal principal) {
		requireCorporateResultsSubmitter(id, principal);
		goalSheetService.submitCorporateScorecardResults(id);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/results/submit")
	public String submitCorporateScorecardResultsFromView(@PathVariable Long id, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireCorporateResultsSubmitter(id, principal);
		try {
			goalSheetService.submitCorporateScorecardResults(id);
			redirectAttributes.addFlashAttribute("successMessage", "Corporate Scorecard results submitted for Board review.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@PatchMapping("/{id}/results/approve")
	public ResponseEntity<Void> approveCorporateScorecardResults(@PathVariable Long id,
			@RequestParam(required = false) String comments, Principal principal) {
		requireGoalSheetApprover(id, principal);
		goalSheetService.approveCorporateScorecardResults(id, comments);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/results/approve")
	public String approveCorporateScorecardResultsFromView(@PathVariable Long id, Principal principal,
			@RequestParam(required = false) String comments, RedirectAttributes redirectAttributes) {
		try {
			requireGoalSheetApprover(id, principal);
			goalSheetService.approveCorporateScorecardResults(id, comments);
			redirectAttributes.addFlashAttribute("successMessage", "Corporate Scorecard results approved.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
	}

	@PatchMapping("/{id}/reopen")
	public ResponseEntity<Void> reopenCorporateScorecard(@PathVariable Long id, @RequestParam String reason,
			Principal principal) {
		requireGoalSheetApprover(id, principal);
		goalSheetService.reopenCorporateScorecard(id, reason);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/reopen")
	public String reopenCorporateScorecardFromView(@PathVariable Long id, Principal principal,
			@RequestParam String reason, RedirectAttributes redirectAttributes) {
		try {
			requireGoalSheetApprover(id, principal);
			goalSheetService.reopenCorporateScorecard(id, reason);
			redirectAttributes.addFlashAttribute("successMessage",
					"Corporate Scorecard reopened for revision. Previous results and approval are no longer active.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + id;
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
	public ResponseEntity<Void> deactivateGoalSheet(@PathVariable Long id, Principal principal) {
		log.info("Request to deactivate goal sheet ID: {}", id);
		requireAdministrator(principal);
		goalSheetService.deactivateGoalSheet(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activateGoalSheet(@PathVariable Long id, Principal principal) {
		log.info("Request to activate goal sheet ID: {}", id);
		requireAdministrator(principal);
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
						|| "ROLE_HR_ADMINISTRATOR".equalsIgnoreCase(role)
						|| "CHIEF_HR".equalsIgnoreCase(role) || "ROLE_CHIEF_HR".equalsIgnoreCase(role));
	}

	private Employee getCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to manage goal sheets.");
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		Employee employee = EmployeeIdentityResolver
				.resolve(employeeRepository, principal.getName(), user.getEmailAddress()).orElse(null);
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

	private void requireGoalSheetSubmitter(Long id, Principal principal) {
		requireGoalSheetSubmitter(getGoalSheet(id), id, principal);
	}

	private void requireGoalSheetSubmitter(GoalSheetDTO sheet, Long id, Principal principal) {
		if ("CorporateScorecard_Assessment".equals(sheet.getTemplateCode())) {
			if (!canSubmitCorporateScorecard(sheet, principal)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN,
						"Only the scorecard setter or an administrator can submit it for Board approval.");
			}
			return;
		}
		requireEmployeeActor(id, principal);
	}

	private boolean canSubmitCorporateScorecard(GoalSheetDTO sheet, Principal principal) {
		return isAdmin(principal)
				|| hasRole(principal, "OSM") && isGoalSheetCreator(sheet, principal);
	}

	private boolean canEditGoalSheet(GoalSheetDTO goalSheet, Principal principal) {
		if (isAdmin(principal)) {
			return true;
		}
		if (hasRole(principal, "OSM")
				&& (isExecutiveGoalSheet(goalSheet)
						|| "CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode()))
				&& isGoalSheetCreator(goalSheet, principal)) {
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
		Employee employee = findEmployeeForUser(principal);
		return employee != null && employee.getId().equals(goalSheet.getEmployeeId());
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
		User creatorUser = userRepository.findByUsername(creatorLogin).orElse(null);
		return EmployeeIdentityResolver
				.resolve(employeeRepository, creatorLogin,
						creatorUser == null ? null : creatorUser.getEmailAddress())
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

	private void requireGoalSheetApprover(Long id, Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to approve this goal sheet.");
		}
		GoalSheetDTO sheet = getGoalSheet(id);
		if (!canApproveGoalSheet(sheet, principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"You are not the approver designated for this goal sheet.");
		}
	}

	private boolean canApproveGoalSheet(GoalSheetDTO sheet, Principal principal) {
		if (principal == null) {
			return false;
		}
		Employee subject = sheet.getEmployeeId() == null ? null
				: employeeRepository.findById(sheet.getEmployeeId()).orElse(null);
		Employee actor = findEmployeeForUser(principal);
		return GoalSheetApprovalPolicy.canApprove(sheet.getTemplateCode(), sheet.getSupervisorId(),
				subject, actor, getRoleNames(principal));
	}

	private Employee findEmployeeForUser(Principal principal) {
		User user = userRepository.findByUsername(principal.getName()).orElse(null);
		return user == null ? null : EmployeeIdentityResolver
				.resolve(employeeRepository, principal.getName(), user.getEmailAddress()).orElse(null);
	}

	private Set<String> getRoleNames(Principal principal) {
		return userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.filter(java.util.Objects::nonNull)
				.collect(Collectors.toSet());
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
		GoalSheetDTO goalSheet = getGoalSheet(id);
		if (isGoalSheetCreator(goalSheet, principal) || isCorporateScorecardReviewer(goalSheet, principal)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
		if (!canViewGoalSheet(goalSheet, actor, principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not allowed to view this goal sheet.");
		}
	}

	private boolean isCorporateScorecardReviewer(GoalSheetDTO sheet, Principal principal) {
		return "CorporateScorecard_Assessment".equals(sheet.getTemplateCode())
				&& hasRole(principal, "BOARD", "COMPANY_SECRETARY", "CS", "CEO", "DIRECTOR",
						"VERTICAL_DIRECTOR", "OSM");
	}

	private List<GoalSheetDTO> filterVisibleGoalSheets(List<GoalSheetDTO> goalSheets, Principal principal) {
		if (isAdmin(principal)) {
			return goalSheets;
		}
		if (hasRole(principal, "BOARD", "COMPANY_SECRETARY", "CS")) {
			return goalSheets.stream()
					.filter(goalSheet -> "CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode()))
					.toList();
		}
		Employee actor = getCurrentEmployee(principal);
		return goalSheets.stream()
				.filter(goalSheet -> canViewGoalSheet(goalSheet, actor, principal))
				.toList();
	}

	private boolean canViewGoalSheet(GoalSheetDTO goalSheet, Employee actor, Principal principal) {
		if (isCorporateScorecardReviewer(goalSheet, principal)) {
			return true;
		}
		if (actor.getId().equals(goalSheet.getEmployeeId())
				|| actor.getId().equals(goalSheet.getSupervisorId())) {
			return true;
		}
		if (isGoalSheetCreator(goalSheet, principal)) {
			return true;
		}
		if (goalService.getByGoalSheetId(goalSheet.getId()).stream()
				.anyMatch(goal -> actor.getId().equals(goal.getAssignedEmployeeId()))) {
			return true;
		}
		if (goalSheet.getEmployeeId() == null) {
			return false;
		}
		Employee employee = employeeRepository.findById(goalSheet.getEmployeeId())
				.orElse(null);
		if (employee == null) {
			return false;
		}
		return employee.getManager() != null && actor.getId().equals(employee.getManager().getId())
				|| hasOrganizationalVisibility(employee, actor, principal);
	}

	private List<GoalDTO> goalsVisibleToAssignedAppraiser(GoalSheetDTO sheet, List<GoalDTO> goals,
			Principal principal) {
		if (principal == null || isAdmin(principal)) {
			return goals;
		}
		Employee actor = findEmployeeForUser(principal);
		if (actor == null || java.util.Objects.equals(actor.getId(), sheet.getEmployeeId())
				|| java.util.Objects.equals(actor.getId(), sheet.getSupervisorId())
				|| isGoalSheetCreator(sheet, principal)) {
			return goals;
		}
		List<GoalDTO> assignedGoals = goals.stream()
				.filter(goal -> actor.getId().equals(goal.getAssignedEmployeeId()))
				.toList();
		if (!assignedGoals.isEmpty()) {
			return assignedGoals;
		}
		return goalRepository.findByAssignedEmployeeId(actor.getId()).isEmpty() ? goals : List.of();
	}

	private boolean hasOrganizationalVisibility(Employee subject, Employee actor, Principal principal) {
		if (hasRole(principal, "CEO") || containsTitle(actor, "ceo", "chief executive")) {
			return true;
		}
		if (hasRole(principal, "VERTICAL_DIRECTOR", "DIRECTOR") || containsTitle(actor, "director")) {
			return subject.getVerticalCode() != null && actor.getVerticalCode() != null
					&& subject.getVerticalCode().equalsIgnoreCase(actor.getVerticalCode());
		}
		if (hasRole(principal, "BOARD", "COMPANY_SECRETARY", "CS")) {
			return isExecutiveEmployee(subject);
		}
		return hasRole(principal, "OSM") && isExecutiveEmployee(subject);
	}

	private boolean isExecutiveGoalSheet(GoalSheetDTO goalSheet) {
		if (goalSheet.getEmployeeId() == null) {
			return false;
		}
		return employeeRepository.findById(goalSheet.getEmployeeId())
				.map(GoalSheetController::isExecutiveEmployee)
				.orElse(false);
	}

	private static boolean isExecutiveEmployee(Employee employee) {
		return containsTitle(employee, "ceo", "chief executive", "director", "chief");
	}

	private static boolean containsTitle(Employee employee, String... terms) {
		String title = ((employee.getPositionJobTitle() == null ? "" : employee.getPositionJobTitle()) + " "
				+ (employee.getDesignationCode() == null ? "" : employee.getDesignationCode()))
				.toLowerCase(java.util.Locale.ROOT);
		return java.util.Arrays.stream(terms).anyMatch(title::contains);
	}

	private boolean hasRole(Principal principal, String... expectedRoles) {
		if (principal == null) {
			return false;
		}
		return userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.filter(java.util.Objects::nonNull)
				.map(role -> role.trim().toUpperCase(java.util.Locale.ROOT).replace(' ', '_')
						.replaceFirst("^ROLE_", ""))
				.anyMatch(role -> java.util.Arrays.stream(expectedRoles)
						.anyMatch(expected -> expected.equalsIgnoreCase(role)));
	}

	private void requireAdministrator(Principal principal) {
		if (!isGoalSheetAdministrator(principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only an administrator or HR administrator can activate or deactivate goal sheets.");
		}
	}

	private boolean isGoalSheetAdministrator(Principal principal) {
		return principal != null && userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.filter(java.util.Objects::nonNull)
				.anyMatch(roleName -> {
					String role = roleName.trim();
					return "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
							|| "HR_ADMIN".equalsIgnoreCase(role) || "ROLE_HR_ADMIN".equalsIgnoreCase(role)
							|| "HR ADMINISTRATOR".equalsIgnoreCase(role)
							|| "HR_ADMINISTRATOR".equalsIgnoreCase(role)
							|| "ROLE_HR_ADMINISTRATOR".equalsIgnoreCase(role)
							|| "CHIEF HR".equalsIgnoreCase(role) || "CHIEF_HR".equalsIgnoreCase(role)
							|| "ROLE_CHIEF_HR".equalsIgnoreCase(role);
				});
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
		Employee subject = employeeRepository.findById(employeeId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found."));
		if (hasRole(principal, "OSM") && isExecutiveEmployee(subject)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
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
			if (sheet.getCorporateResultsSubmittedAt() != null
					|| sheet.getCorporateResultsApprovedAt() != null) {
				return false;
			}
			if (sheet.getStatus() != ApplicationStatus.ACCEPTED
					&& sheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
				return false;
			}
		} else if ((sheet.getStatus() != ApplicationStatus.APPROVED
				&& sheet.getStatus() != ApplicationStatus.ACCEPTED
				&& sheet.getStatus() != ApplicationStatus.IN_PROGRESS)
				|| goal.getEmployeeReviewStatus() != GoalReviewStatus.ACCEPTED
				|| goal.getEmployeeCompletionSavedAt() == null && goal.getStatus() != KpiStatus.COMPLETED) {
			return false;
		}
		if (requiresAssignedAppraiser(sheet.getEmployeeId(), sheet.getTemplateCode())) {
			if (goal.getAssignedEmployeeId() == null || principal == null) {
				return false;
			}
			Employee employee = findEmployeeForUser(principal);
			return employee != null && employee.getId().equals(goal.getAssignedEmployeeId());
		}
		if (isAdmin(principal) || isGoalSheetCreator(sheet, principal)) {
			return true;
		}
		return findGoalSheetCreator(sheet.getCreatedBy()) == null && isSupervisorOfSheet(sheet, principal);
	}

	private boolean canUpdateCorporateResult(GoalSheetDTO sheet, GoalDTO goal, Principal principal) {
		if (!"CorporateScorecard_Assessment".equals(sheet.getTemplateCode())
				|| sheet.getCorporateResultsSubmittedAt() != null
				|| sheet.getCorporateResultsApprovedAt() != null
				|| (sheet.getStatus() != ApplicationStatus.ACCEPTED
						&& sheet.getStatus() != ApplicationStatus.IN_PROGRESS)) {
			return false;
		}
		if (isAdmin(principal) || hasRole(principal, "OSM") && isGoalSheetCreator(sheet, principal)) {
			return true;
		}
		if (principal == null || goal.getAssignedEmployeeId() == null) {
			return false;
		}
		Employee employee = findEmployeeForUser(principal);
		return employee != null && employee.getId().equals(goal.getAssignedEmployeeId());
	}

	private void requireCanUpdateCorporateGoalResult(Long id, Long goalId, Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to update KPI results.");
		}
		requireCanViewGoalSheet(id, principal);
		GoalSheetDTO sheet = getGoalSheet(id);
		GoalDTO goal = goalService.getGoalById(goalId);
		if (!"CorporateScorecard_Assessment".equals(sheet.getTemplateCode())
				|| !id.equals(goal.getGoalSheetId())
				|| !(canUpdateCorporateResult(sheet, goal, principal) || canRateGoal(sheet, goal, principal))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only an assigned KPI owner, appraiser, scorecard owner, or administrator can update results.");
		}
	}

	private void requireCorporateResultsSubmitter(Long id, Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to submit Corporate Scorecard results.");
		}
		requireCanViewGoalSheet(id, principal);
		GoalSheetDTO sheet = getGoalSheet(id);
		if (!"CorporateScorecard_Assessment".equals(sheet.getTemplateCode())
				|| !(isAdmin(principal) || hasRole(principal, "OSM")
						&& isGoalSheetCreator(sheet, principal))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the scorecard owner or an administrator can submit results for Board review.");
		}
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
