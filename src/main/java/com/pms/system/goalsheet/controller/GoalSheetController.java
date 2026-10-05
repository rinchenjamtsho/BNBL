package com.pms.system.goalsheet.controller;

import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.repository.PerformanceCycleRepository;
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
	private final PerformanceCycleRepository performanceCycleRepository;
	private final EmployeeRepository employeeRepository;
	private final UserRepository userRepository;

	private static String DISPLAY_GOAL_SHEET_FORM = "goalsheet/goal-sheet-form";
	private static String DISPLAY_GOAL_SHEET_LIST = "goalsheet/goal-sheet-list";

	@GetMapping
	public String index() {
		return "redirect:/goal-sheets/all";
	}

	@GetMapping("/form")
	public String showGoalSheetForm(Model model) {
		log.info("Get the goal sheet form");
		GoalSheetDTO goalSheet = new GoalSheetDTO();
		model.addAttribute("goalSheet", goalSheet);
		List<PerformanceCycle> performanceCycles = performanceCycleRepository.findAll();
		model.addAttribute("performanceCycles", performanceCycles);
		return DISPLAY_GOAL_SHEET_FORM;
	}

	@PostMapping("/save")
	public String saveGoalSheet(@Valid @ModelAttribute("goalSheet") GoalSheetDTO goalSheetDTO, BindingResult result,
			Model model, RedirectAttributes redirectAttributes, Principal principal) {

		if (result.hasErrors()) {
			model.addAttribute("performanceCycles", performanceCycleRepository.findAll());
			model.addAttribute("error", "Please correct the highlighted goal sheet fields.");
			return DISPLAY_GOAL_SHEET_FORM;
		}

		if (goalSheetDTO.getId() == null) {
			requireCanCreateGoalSheet(goalSheetDTO, principal);
			goalSheetService.createGoalSheet(goalSheetDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Goal sheet created successfully.");
		} else {
			requireCanEditGoalSheet(goalSheetDTO.getId(), principal);
			goalSheetService.updateGoalSheet(goalSheetDTO.getId(), goalSheetDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Goal sheet updated successfully.");
		}

		return "redirect:/goal-sheets/all";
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
			goalSheets = goalSheetService.getAllGoalSheets().stream()
					.filter(sheet -> visibleEmployeeIds.contains(sheet.getEmployeeId())
							|| actor.getId().equals(sheet.getSupervisorId()))
					.toList();
		}
		model.addAttribute("goalSheets", goalSheets);
		return DISPLAY_GOAL_SHEET_LIST;
	}

	@GetMapping("/active")
	public ResponseEntity<List<GoalSheetDTO>> getActiveGoalSheets() {
		return ResponseEntity.ok(goalSheetService.getActiveGoalSheets());
	}

	@GetMapping("/edit/{id}")
	public String editGoalSheet(@PathVariable Long id, Model model, Principal principal) {
		requireCanEditGoalSheet(id, principal);
		GoalSheetDTO goalSheet = goalSheetService.getGoalSheetById(id);
		model.addAttribute("goalSheet", goalSheet);
		List<PerformanceCycle> performanceCycles = performanceCycleRepository.findAll();
		model.addAttribute("performanceCycles", performanceCycles);
		return DISPLAY_GOAL_SHEET_FORM;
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
		goalSheetService.requestRevision(id, comments);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/request-revision")
	public String requestRevisionFromList(@PathVariable Long id, Principal principal,
			@RequestParam(name = "comments", required = false) String comments, RedirectAttributes redirectAttributes) {
		try {
			requireGoalSheetParticipant(id, principal);
			goalSheetService.requestRevision(id, comments);
			redirectAttributes.addFlashAttribute("successMessage", "Revision requested and justification recorded.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheets/all";
	}

	@PatchMapping("/{id}/accept")
	public ResponseEntity<Void> acceptGoalSheet(@PathVariable Long id, Principal principal) {
		log.info("Request to accept goal sheet ID: {}", id);
		requireEmployeeActor(id, principal);
		goalSheetService.acceptGoalSheet(id);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/accept")
	public String acceptGoalSheetFromList(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
		try {
			requireEmployeeActor(id, principal);
			goalSheetService.acceptGoalSheet(id);
			redirectAttributes.addFlashAttribute("successMessage", "Goal sheet accepted and locked for editing.");
		} catch (IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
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
						|| "APPROVER".equalsIgnoreCase(role) || "ROLE_APPROVER".equalsIgnoreCase(role));
	}

	private Employee getCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to manage goal sheets.");
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		if (user.getEmailAddress() == null || user.getEmailAddress().isBlank()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account is not linked to an employee profile.");
		}
		return employeeRepository.findByEmailIgnoreCase(user.getEmailAddress().trim())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "No employee profile matches your account."));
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

	private void requireSupervisorActor(Long id, Principal principal) {
		Employee actor = getCurrentEmployee(principal);
		GoalSheetDTO goalSheet = getGoalSheet(id);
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
		Employee employee = employeeRepository.findById(goalSheet.getEmployeeId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found."));
		if (employee.getManager() == null || !actor.getId().equals(employee.getManager().getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the employee or their direct supervisor can request a revision.");
		}
	}

	private void requireCanEditGoalSheet(Long id, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
		GoalSheetDTO goalSheet = getGoalSheet(id);
		if (actor.getId().equals(goalSheet.getEmployeeId())) {
			return;
		}
		requireSupervisorActor(id, principal);
	}

	private void requireCanCreateGoalSheet(GoalSheetDTO goalSheet, Principal principal) {
		Employee actor = getCurrentEmployee(principal);
		Employee subject = employeeRepository.findById(goalSheet.getEmployeeId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found."));
		boolean isSubject = actor.getId().equals(subject.getId());
		boolean isManager = subject.getManager() != null && actor.getId().equals(subject.getManager().getId());
		if (!isSubject && !isManager) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the employee or their direct supervisor can create this goal sheet.");
		}
		if (isManager) {
			goalSheet.setSupervisorId(actor.getId());
		} else if (subject.getManager() != null) {
			goalSheet.setSupervisorId(subject.getManager().getId());
		}
	}
}
