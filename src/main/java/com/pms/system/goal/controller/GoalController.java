package com.pms.system.goal.controller;

import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.goal.service.GoalService;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.StrategicObjective;
import com.pms.system.pms.entity.Okr;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.pms.entity.Employee;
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
	private final EmployeeRepository employeeRepository;
	private final UserRepository userRepository;
	private final GoalSheetRepository goalSheetRepository;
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
		populateGoalFormOptions(model);
		return DISPLAY_GOAL_FORM;
	}

	@PostMapping("/save")
	public String saveGoal(@Valid @ModelAttribute("goal") GoalDTO goalDTO, BindingResult result,
			Model model, RedirectAttributes redirectAttributes, Principal principal) {

		if (result.hasErrors()) {
			populateGoalFormOptions(model);
			model.addAttribute("error", "Please correct the highlighted goal fields.");
			return DISPLAY_GOAL_FORM;
		}

		try {
			requireGoalEditor(goalDTO.getGoalSheetId(), principal);
			if (goalDTO.getId() == null) {
				goalService.createGoal(goalDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Goal created successfully.");
			} else {
				goalService.updateGoal(goalDTO.getId(), goalDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Goal updated successfully.");
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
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
		if (isAdmin(principal)) {
			goals = goalService.getAllGoals();
		} else {
			Set<Long> visibleSheetIds = getVisibleGoalSheetIds(principal);
			goals = visibleSheetIds.stream().flatMap(sheetId -> goalService.getByGoalSheetId(sheetId).stream())
					.collect(Collectors.toMap(GoalDTO::getId, goal -> goal, (first, ignored) -> first)).values().stream().toList();
		}
		model.addAttribute("goals", goals);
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
		model.addAttribute("goal", goal);
		populateGoalFormOptions(model);
		return DISPLAY_GOAL_FORM;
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
	public ResponseEntity<Void> deactivateGoal(@PathVariable Long id) {
		log.info("Request to deactivate goal ID: {}", id);
		goalService.deactivateGoal(id);
		return ResponseEntity.noContent().build();
	}

	private void populateGoalFormOptions(Model model) {
		model.addAttribute("goalSheets", goalSheetRepository.findAll());
		model.addAttribute("strategicObjectives", strategicObjectiveRepository.findByActiveTrueOrderByObjectiveNameAsc());
		model.addAttribute("okrs", okrRepository.findByActiveTrueOrderByObjectiveAsc());
		model.addAttribute("bscPerspectives", bscPerspectiveRepository.findAll());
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
		if (actor.getId().equals(sheet.getEmployeeId())) {
			return;
		}
		Employee subject = employeeRepository.findById(sheet.getEmployeeId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found."));
		if (subject.getManager() == null || !actor.getId().equals(subject.getManager().getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the employee or their direct supervisor can edit this goal.");
		}
	}

	private void requireGoalOwner(Long goalId, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
		GoalDTO goal = goalService.getGoalById(goalId);
		GoalSheet sheet = goalSheetRepository.findById(goal.getGoalSheetId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal sheet not found."));
		if (!actor.getId().equals(sheet.getEmployeeId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the employee who owns this goal can update its progress.");
		}
	}

	private Employee getCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to manage goals.");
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

	    private Set<Long> getVisibleGoalSheetIds(Principal principal) {
		Employee employee = getCurrentEmployee(principal);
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
}
