package com.pms.system.goal.controller;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.goal.service.GoalService;
import com.pms.system.goal.service.TaskService;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.goalsheet.GoalSheetApprovalPolicy;
import com.pms.system.employee.EmployeeIdentityResolver;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.TaskDTO;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.KpiStatus;
import com.pms.system.pms.entity.StrategicObjective;
import com.pms.system.pms.entity.Okr;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;
import com.pms.system.pms.repository.OkrRepository;
import com.pms.system.pms.repository.BscPerspectiveRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/goals")
@Slf4j
public class GoalController {

	private final GoalService goalService;
	private final TaskService taskService;
	private final GoalSheetService goalSheetService;
	private final EmployeeRepository employeeRepository;
	private final UserRepository userRepository;
	private final GoalSheetRepository goalSheetRepository;
	private final GoalRepository goalRepository;
	private final StrategicObjectiveRepository strategicObjectiveRepository;
	private final OkrRepository okrRepository;
	private final BscPerspectiveRepository bscPerspectiveRepository;

	private static String DISPLAY_GOAL_FORM = "goal/goal-form";
	private static String DISPLAY_GOAL_LIST = "goal/goal-list";

	@GetMapping
	public String index() {
		return "redirect:/goals/all";
	}

	@GetMapping("/form")
	public String showGoalForm(Model model) {
		log.info("Get the goal form");
		GoalDTO goal = new GoalDTO();
		model.addAttribute("goal", goal);
		model.addAttribute("goalCodePreview", goalService.getNextGoalCode());
		populateGoalFormOptions(model);
		return DISPLAY_GOAL_FORM;
	}

	@PostMapping("/save")
	public String saveGoal(@Valid @ModelAttribute("goal") GoalDTO goalDTO, BindingResult result,
			Model model, RedirectAttributes redirectAttributes, Principal principal) {

		if (result.hasErrors()) {
			if (goalDTO.getId() != null) {
				redirectAttributes.addFlashAttribute("error", "Please correct the highlighted goal fields.");
				return "redirect:/goals/edit/" + goalDTO.getId();
			}
			populateGoalFormOptions(model);
			model.addAttribute("goalCodePreview", goalService.getNextGoalCode());
			model.addAttribute("error", "Please correct the highlighted goal fields.");
			return DISPLAY_GOAL_FORM;
		}

		try {
			if (goalDTO.getId() == null) {
				requireGoalEditor(goalDTO.getGoalSheetId(), principal);
				goalService.createGoal(goalDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Goal created successfully.");
			} else {
				GoalDTO existingGoal = goalService.getGoalById(goalDTO.getId());
				requireGoalEditor(existingGoal.getGoalSheetId(), principal);
				GoalSheet goalSheet = goalSheetRepository.findById(existingGoal.getGoalSheetId())
						.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal sheet not found."));
				goalDTO.setGoalSheetId(existingGoal.getGoalSheetId());
				goalDTO.setGoalTitle(existingGoal.getGoalTitle());
				goalDTO.setGoalCode(existingGoal.getGoalCode());
				goalDTO.setWeightage(existingGoal.getWeightage());
				goalDTO.setDeadline(existingGoal.getDeadline());
				goalDTO.setTarget(existingGoal.getTarget());
				goalDTO.setMeasures(existingGoal.getMeasures());
				goalDTO.setRatingGuideline(existingGoal.getRatingGuideline());
				goalDTO.setRemarks(existingGoal.getRemarks());
				goalService.updateGoal(goalDTO.getId(), goalDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Goal updated successfully.");
				if (goalSheet.getStatus() == ApplicationStatus.REVISION_REQUESTED) {
					return "redirect:/goal-sheets/edit/" + goalSheet.getId() + "?tab=goals";
				}
				return "redirect:/goals/edit/" + existingGoal.getId() + "?tab=tasks";
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
			if (goalDTO.getId() != null) {
				redirectAttributes.addFlashAttribute("error", e.getMessage());
				return "redirect:/goals/edit/" + goalDTO.getId();
			}
			populateGoalFormOptions(model);
			model.addAttribute("error", e.getMessage());
			return DISPLAY_GOAL_FORM;
		}

		return "redirect:/goals/all";
	}

	@GetMapping("/all")
	public String showAllGoals(Model model, Principal principal) {
		log.info("Show all goals");
		List<GoalDTO> goals;
		Set<Long> assignedAppraiserGoalIds = Set.of();
		if (isAdmin(principal)) {
			goals = goalService.getAllGoals();
		} else {
			Employee employee = getCurrentEmployee(principal);
			Set<Long> visibleSheetIds = getVisibleGoalSheetIds(employee);
			List<GoalDTO> visibleGoals = visibleSheetIds.stream()
					.flatMap(sheetId -> goalService.getByGoalSheetId(sheetId).stream())
					.collect(Collectors.toMap(GoalDTO::getId, goal -> goal, (first, ignored) -> first))
					.values().stream().toList();
			List<Goal> assignedGoals = goalRepository.findByAssignedEmployeeId(employee.getId());
			assignedAppraiserGoalIds = assignedGoals.stream()
					.map(Goal::getId)
					.collect(Collectors.toSet());
			Set<Long> assignedOnlySheetIds = assignedGoals.stream()
					.map(Goal::getGoalSheetId)
					.filter(sheetId -> sheetId != null && !visibleSheetIds.contains(sheetId))
					.collect(Collectors.toSet());
			Set<Long> listedGoalIds = visibleGoals.stream()
					.map(GoalDTO::getId)
					.collect(Collectors.toSet());
			goals = new ArrayList<>(visibleGoals);
			for (Long sheetId : assignedOnlySheetIds) {
				goalService.getByGoalSheetId(sheetId).stream()
						.filter(goal -> employee.getId().equals(goal.getAssignedEmployeeId()))
						.filter(goal -> listedGoalIds.add(goal.getId()))
						.forEach(goals::add);
			}
		}
		model.addAttribute("goals", goals);
		model.addAttribute("assignedAppraiserGoalIds", assignedAppraiserGoalIds);
		return DISPLAY_GOAL_LIST;
	}

	@GetMapping("/active")
	public ResponseEntity<List<GoalDTO>> getActiveGoals() {
		return ResponseEntity.ok(goalService.getActiveGoals());
	}

	@GetMapping("/edit/{id}")
	public String editGoal(@PathVariable Long id, Model model, Principal principal) {
		GoalDTO goal = goalService.getGoalById(id);
		requireGoalEditor(goal.getGoalSheetId(), principal);
		GoalSheet goalSheet = goalSheetRepository.findById(goal.getGoalSheetId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal sheet not found."));
		model.addAttribute("goal", goal);
		model.addAttribute("goalSheet", goalSheet);
		model.addAttribute("goalSheetDeadline",
				goalSheet.getExtendedDeadline() != null ? goalSheet.getExtendedDeadline() : goalSheet.getFinalDeadline());
		model.addAttribute("canEditGoalHeader", goalSheet.getStatus() == ApplicationStatus.DRAFT
				|| goalSheet.getStatus() == ApplicationStatus.REVISION_REQUESTED);
		model.addAttribute("canTrackGoal",
				(goalSheet.getStatus() == ApplicationStatus.ACCEPTED
						|| goalSheet.getStatus() == ApplicationStatus.IN_PROGRESS)
						&& canAcceptGoalSheet(goalSheet, principal)
						&& goal.getStatus() != com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED
						&& goal.getStatus() != com.pms.system.enums.KpiStatus.COMPLETED);
		model.addAttribute("canSubmitGoalCompletion",
				(goalSheet.getStatus() == ApplicationStatus.ACCEPTED
						|| goalSheet.getStatus() == ApplicationStatus.IN_PROGRESS)
						&& canAcceptGoalSheet(goalSheet, principal)
						&& goal.getStatus() != com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED
						&& goal.getStatus() != com.pms.system.enums.KpiStatus.COMPLETED);
		model.addAttribute("canReviewGoalCompletion",
				goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED
						&& canReviewGoalSheet(goalSheet, principal));
		model.addAttribute("canReviewGoalSheet", goalSheet.getStatus() == ApplicationStatus.SUBMITTED
				&& canReviewGoalSheet(goalSheet, principal));
		model.addAttribute("canAcceptGoalSheet",
				(goalSheet.getStatus() == ApplicationStatus.DRAFT
						|| goalSheet.getStatus() == ApplicationStatus.SUBMITTED
						|| goalSheet.getStatus() == ApplicationStatus.APPROVED)
				&& canAcceptGoalSheet(goalSheet, principal));
		populateGoalFormOptions(model);
		model.addAttribute("tasks", taskService.getTasksByGoalId(id));
		return DISPLAY_GOAL_FORM;
	}

	@PostMapping("/{id}/review/approve")
	public String approveGoalSheetFromGoal(@PathVariable Long id,
			@RequestParam(name = "comments", required = false) String comments,
			Principal principal, RedirectAttributes redirectAttributes) {
		GoalDTO goal = goalService.getGoalById(id);
		requireGoalSheetReviewer(goal.getGoalSheetId(), principal);
		try {
			goalSheetService.approveGoalSheet(goal.getGoalSheetId(), comments);
			redirectAttributes.addFlashAttribute("successMessage",
					"Goal sheet approved. The employee can now accept it and begin tracking.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goals/edit/" + id;
	}

	@PostMapping("/{id}/review/return")
	public String returnGoalSheetForRevision(@PathVariable Long id, @RequestParam String comments,
			Principal principal, RedirectAttributes redirectAttributes) {
		GoalDTO goal = goalService.getGoalById(id);
		requireGoalSheetReviewer(goal.getGoalSheetId(), principal);
		try {
			goalSheetService.requestRevision(goal.getGoalSheetId(), comments);
			redirectAttributes.addFlashAttribute("successMessage",
					"Goal sheet returned for revision. Justification: " + comments);
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/edit/" + goal.getGoalSheetId() + "?tab=goals";
	}

	@PostMapping("/{id}/accept-goal-sheet")
	public String acceptGoalSheetFromGoal(@PathVariable Long id, Principal principal,
			RedirectAttributes redirectAttributes) {
		GoalDTO goal = goalService.getGoalById(id);
		requireGoalSheetOwner(goal.getGoalSheetId(), principal);
		try {
			goalSheetService.acceptGoalSheet(goal.getGoalSheetId());
			redirectAttributes.addFlashAttribute("successMessage",
					"Goal sheet accepted. You can now track this objective.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + goal.getGoalSheetId();
	}

	@PostMapping("/{id}/request-goal-sheet-revision")
	public String requestGoalSheetRevisionFromGoal(@PathVariable Long id, @RequestParam String comments,
			Principal principal, RedirectAttributes redirectAttributes) {
		GoalDTO goal = goalService.getGoalById(id);
		requireGoalSheetOwner(goal.getGoalSheetId(), principal);
		try {
			goalSheetService.requestRevisionByEmployee(goal.getGoalSheetId(), comments);
			redirectAttributes.addFlashAttribute("successMessage",
					"Goal sheet returned for revision. Justification: " + comments);
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/view/" + goal.getGoalSheetId();
	}

	@PostMapping("/{id}/completion/submit")
	public String submitGoalCompletion(@PathVariable Long id,
			Principal principal, RedirectAttributes redirectAttributes) {
		try {
			requireGoalTrackingAvailable(id, principal);
			goalService.submitGoalCompletion(id);
			redirectAttributes.addFlashAttribute("successMessage",
					"Goal achievement submitted to your supervisor for approval.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goals/edit/" + id + "?tab=tasks";
	}

	@PostMapping("/{id}/completion/approve")
	public String approveGoalCompletion(@PathVariable Long id,
			@RequestParam(name = "comments", required = false) String comments,
			Principal principal, RedirectAttributes redirectAttributes) {
		GoalDTO goal = goalService.getGoalById(id);
		requireGoalSheetReviewer(goal.getGoalSheetId(), principal);
		try {
			goalService.approveGoalCompletion(id, comments);
			redirectAttributes.addFlashAttribute("successMessage", "Goal achievement approved.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goals/edit/" + id + "?tab=tasks";
	}

	@PostMapping("/{id}/completion/return")
	public String returnGoalCompletion(@PathVariable Long id, @RequestParam String comments,
			Principal principal, RedirectAttributes redirectAttributes) {
		GoalDTO goal = goalService.getGoalById(id);
		requireGoalSheetReviewer(goal.getGoalSheetId(), principal);
		try {
			goalService.returnGoalCompletion(id, comments);
			redirectAttributes.addFlashAttribute("successMessage", "Goal achievement returned for revision.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goals/edit/" + id + "?tab=tasks";
	}

	@GetMapping("/code/{goalCode}")
	public ResponseEntity<GoalDTO> getGoalByCode(@PathVariable String goalCode) {
		return ResponseEntity.ok(goalService.getGoalByCode(goalCode));
	}

	@GetMapping("/goal-sheet/{goalSheetId}")
	public ResponseEntity<List<GoalDTO>> getByGoalSheetId(@PathVariable Long goalSheetId) {
		return ResponseEntity.ok(goalService.getByGoalSheetId(goalSheetId));
	}

	@GetMapping("/strategic-objective/{strategicObjectiveId}")
	public ResponseEntity<List<GoalDTO>> getByStrategicObjectiveId(@PathVariable Long strategicObjectiveId) {
		return ResponseEntity.ok(goalService.getByStrategicObjectiveId(strategicObjectiveId));
	}

	@GetMapping("/okr/{okrId}")
	public ResponseEntity<List<GoalDTO>> getByOkrId(@PathVariable Long okrId) {
		return ResponseEntity.ok(goalService.getByOkrId(okrId));
	}

	@GetMapping("/bsc-perspective/{bscPerspectiveId}")
	public ResponseEntity<List<GoalDTO>> getByBscPerspectiveId(@PathVariable Long bscPerspectiveId) {
		return ResponseEntity.ok(goalService.getByBscPerspectiveId(bscPerspectiveId));
	}

	@PutMapping("/{id}")
	public ResponseEntity<GoalDTO> updateGoal(@PathVariable Long id, @Valid @RequestBody GoalDTO dto,
			Principal principal) {
		log.info("Request to update goal ID: {}", id);
		requireGoalEditor(dto.getGoalSheetId(), principal);
		return ResponseEntity.ok(goalService.updateGoal(id, dto));
	}

	@PatchMapping("/{id}/progress")
	public ResponseEntity<Void> updateProgress(@PathVariable Long id, @RequestParam Double progressPercentage,
			@RequestParam String progressComment, Principal principal) {
		log.info("Request to update goal progress ID: {}", id);
		requireGoalOwner(id, principal);
		goalService.updateProgress(id, progressPercentage, progressComment);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/progress")
	public String updateProgressFromForm(@PathVariable Long id, @RequestParam Double progressPercentage,
			@RequestParam String progressComment, Principal principal, RedirectAttributes redirectAttributes) {
		requireGoalOwner(id, principal);
		goalService.updateProgress(id, progressPercentage, progressComment);
		redirectAttributes.addFlashAttribute("successMessage", "Goal progress updated successfully.");
		return "redirect:/goals/all";
	}

	@PatchMapping("/{id}/deactivate")
	public ResponseEntity<Void> deactivateGoal(@PathVariable Long id, Principal principal) {
		log.info("Request to deactivate goal ID: {}", id);
		GoalDTO goal = goalService.getGoalById(id);
		requireGoalEditor(goal.getGoalSheetId(), principal);
		try {
			goalService.deactivateGoal(id);
		} catch (IllegalStateException exception) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage(), exception);
		}
		return ResponseEntity.noContent().build();
	}

	private void populateGoalFormOptions(Model model) {
		model.addAttribute("goalSheets", goalSheetRepository.findAll());
		model.addAttribute("strategicObjectives", strategicObjectiveRepository.findByActiveTrueOrderByObjectiveNameAsc());
		model.addAttribute("okrs", okrRepository.findByActiveTrueOrderByObjectiveAsc());
		model.addAttribute("bscPerspectives", bscPerspectiveRepository.findByActiveTrueOrderByDisplayOrderAsc());
	}
	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activateGoal(@PathVariable Long id) {
		log.info("Request to activate goal ID: {}", id);
		goalService.activateGoal(id);
		return ResponseEntity.noContent().build();
	}

	private void requireGoalEditor(Long goalSheetId, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
		GoalSheet sheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal sheet not found."));
		if (actor.getId().equals(sheet.getEmployeeId()) || actor.getId().equals(sheet.getSupervisorId())) {
			return;
		}
		Employee subject = employeeRepository.findById(sheet.getEmployeeId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found."));
		if (subject.getManager() == null || !actor.getId().equals(subject.getManager().getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the employee or their direct supervisor can edit this goal.");
		}
	}

	private void requireGoalOwner(Long goalId, Principal principal) {
		Employee actor = getCurrentEmployee(principal);
		GoalDTO goal = goalService.getGoalById(goalId);
		GoalSheet sheet = goalSheetRepository.findById(goal.getGoalSheetId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal sheet not found."));
		if (!actor.getId().equals(sheet.getEmployeeId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the employee who owns this goal can update its progress.");
		}
	}

	private boolean canReviewGoalSheet(GoalSheet sheet, Principal principal) {
		if (principal == null) {
			return false;
		}
		Employee subject = sheet.getEmployeeId() == null ? null
				: employeeRepository.findById(sheet.getEmployeeId()).orElse(null);
		User user = userRepository.findByUsername(principal.getName()).orElse(null);
		Employee actor = user == null ? null
				: EmployeeIdentityResolver.resolve(employeeRepository, principal.getName(), user.getEmailAddress())
						.orElse(null);
		Set<String> roles = user == null ? Set.of() : user.getUserRoles().stream()
				.map(userRole -> userRole.getRole().getRoleName())
				.filter(java.util.Objects::nonNull)
				.collect(Collectors.toSet());
		return GoalSheetApprovalPolicy.canApprove(sheet.getTemplateCode(), sheet.getSupervisorId(),
				subject, actor, roles);
	}

	private boolean canAcceptGoalSheet(GoalSheet sheet, Principal principal) {
		if (principal == null) {
			return false;
		}
		User user = userRepository.findByUsername(principal.getName()).orElse(null);
		Employee employee = user == null ? null
				: EmployeeIdentityResolver.resolve(employeeRepository, principal.getName(), user.getEmailAddress())
						.orElse(null);
		return employee != null && employee.getId().equals(sheet.getEmployeeId());
	}

	private void requireGoalSheetReviewer(Long goalSheetId, Principal principal) {
		GoalSheet sheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal sheet not found."));
		if (!canReviewGoalSheet(sheet, principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the approver or direct supervisor can review this goal sheet.");
		}
	}

	private void requireGoalSheetOwner(Long goalSheetId, Principal principal) {
		GoalSheet sheet = goalSheetRepository.findById(goalSheetId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal sheet not found."));
		if (isAdmin(principal) || getCurrentEmployee(principal).getId().equals(sheet.getEmployeeId())) {
			return;
		}
		throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the employee who owns this goal sheet can accept it.");
	}

	private Employee getCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to manage goals.");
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
				: "No unique employee profile matches your account. Use your employee code as the login ID or contact an administrator.";
		throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
	}

	private boolean isAdmin(Principal principal) {
		return principal != null && userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "APPROVER".equalsIgnoreCase(role) || "ROLE_APPROVER".equalsIgnoreCase(role));
	}

	private Set<Long> getVisibleGoalSheetIds(Employee employee) {
		Set<Long> employeeIds = employeeRepository.findByManagerId(employee.getId()).stream()
			.map(Employee::getId).collect(Collectors.toSet());
		employeeIds.add(employee.getId());
		Set<Long> sheetIds = employeeIds.stream()
			.flatMap(employeeId -> goalSheetRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream())
			.map(sheet -> sheet.getId()).collect(Collectors.toSet());
		goalSheetRepository.findBySupervisorIdOrderByCreatedAtDesc(employee.getId()).stream()
			.map(sheet -> sheet.getId()).forEach(sheetIds::add);
		return sheetIds;
	}

	@PostMapping("/{goalId}/tasks/add")
	public String addTask(@PathVariable Long goalId, @ModelAttribute TaskDTO task,
			@RequestParam(name = "supportingDocumentFile", required = false) MultipartFile supportingDocument,
			Principal principal, RedirectAttributes redirectAttributes) {
		try {
			requireGoalTrackingAvailable(goalId, principal);
			task.setGoalId(goalId);
			taskService.createTask(task, supportingDocument);
			redirectAttributes.addFlashAttribute("successMessage", "Task added successfully.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goals/edit/" + goalId + "?tab=tasks";
	}

	@PostMapping("/{goalId}/tasks/{taskId}")
	public String updateTask(@PathVariable Long goalId, @PathVariable Long taskId,
			@ModelAttribute TaskDTO task,
			@RequestParam(name = "supportingDocumentFile", required = false) MultipartFile supportingDocument,
			Principal principal, RedirectAttributes redirectAttributes) {
		try {
			requireGoalTrackingAvailable(goalId, principal);
			task.setId(taskId);
			task.setGoalId(goalId);
			taskService.updateTask(taskId, task, supportingDocument);
			redirectAttributes.addFlashAttribute("successMessage", "Task updated successfully.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goals/edit/" + goalId + "?tab=tasks";
	}

	@GetMapping("/{goalId}/tasks/{taskId}/document")
	public ResponseEntity<Resource> getTaskDocument(@PathVariable Long goalId, @PathVariable Long taskId,
			@RequestParam(defaultValue = "false") boolean download, Principal principal) {
		requireGoalEditor(goalService.getGoalById(goalId).getGoalSheetId(), principal);
		TaskDTO task = taskService.getTaskById(taskId);
		if (!goalId.equals(task.getGoalId()) || task.getSupportingDocumentPath() == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Supporting document not found.");
		}
		Resource document = taskService.getSupportingDocument(task.getSupportingDocumentPath());
		MediaType mediaType = MediaTypeFactory.getMediaType(task.getSupportingDocument())
				.orElse(MediaType.APPLICATION_OCTET_STREAM);
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(mediaType);
		ContentDisposition disposition = download
				? ContentDisposition.attachment().filename(task.getSupportingDocument(), StandardCharsets.UTF_8).build()
				: ContentDisposition.inline().filename(task.getSupportingDocument(), StandardCharsets.UTF_8).build();
		headers.setContentDisposition(disposition);
		headers.set("X-Content-Type-Options", "nosniff");
		return ResponseEntity.ok().headers(headers).body(document);
	}

	@PostMapping("/{goalId}/tasks/{taskId}/delete")
	public String deleteTask(@PathVariable Long goalId, @PathVariable Long taskId,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireGoalTrackingAvailable(goalId, principal);
		throw new ResponseStatusException(HttpStatus.CONFLICT,
				"Tasks are locked after goal sheet acceptance; task rows cannot be deleted.");
	}

	private void requireGoalTrackingAvailable(Long goalId, Principal principal) {
		GoalDTO goal = goalService.getGoalById(goalId);
		requireGoalEditor(goal.getGoalSheetId(), principal);
		GoalSheet sheet = goalSheetRepository.findById(goal.getGoalSheetId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal sheet not found."));
		if (sheet.getStatus() != ApplicationStatus.ACCEPTED && sheet.getStatus() != ApplicationStatus.IN_PROGRESS) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Goal tracking is available after the employee accepts the goal sheet.");
		}
		if (!canAcceptGoalSheet(sheet, principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the employee assigned to this goal sheet can update completion.");
		}
		if (goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETION_SUBMITTED
				|| goal.getStatus() == com.pms.system.enums.KpiStatus.COMPLETED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"This goal is locked while completion is under review or approved.");
		}
	}
}
