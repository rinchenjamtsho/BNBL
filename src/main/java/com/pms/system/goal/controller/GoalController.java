package com.pms.system.goal.controller;

import java.util.List;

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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.goal.service.GoalService;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.StrategicObjective;
import com.pms.system.pms.entity.Okr;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;
import com.pms.system.pms.repository.OkrRepository;
import com.pms.system.pms.repository.BscPerspectiveRepository;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/goals")
@Slf4j
public class GoalController {

	private final GoalService goalService;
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
		model.addAttribute("goalSheets", goalSheetRepository.findAll());
		model.addAttribute("strategicObjectives", strategicObjectiveRepository.findByActiveTrueOrderByObjectiveNameAsc());
		model.addAttribute("okrs", okrRepository.findByActiveTrueOrderByObjectiveAsc());
		model.addAttribute("bscPerspectives", bscPerspectiveRepository.findAll());
		return DISPLAY_GOAL_FORM;
	}

	@PostMapping("/save")
	public String saveGoal(@Valid @ModelAttribute("goal") GoalDTO goalDTO, BindingResult result,
			RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			log.info("error happened");
			redirectAttributes.addFlashAttribute("error", "There was some error encountered, try again!.");
			return DISPLAY_GOAL_FORM;
		}

		if (goalDTO.getId() == null) {
			goalService.createGoal(goalDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Goal created successfully.");
		} else {
			goalService.updateGoal(goalDTO.getId(), goalDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Goal updated successfully.");
		}

		return "redirect:/goals/form";
	}

	@GetMapping("/all")
	public String showAllGoals(Model model) {
		log.info("Show all goals");
		List<GoalDTO> goals = goalService.getAllGoals();
		model.addAttribute("goals", goals);
		return DISPLAY_GOAL_LIST;
	}

	@GetMapping("/active")
	public ResponseEntity<List<GoalDTO>> getActiveGoals() {
		return ResponseEntity.ok(goalService.getActiveGoals());
	}

	@GetMapping("/edit/{id}")
	public String editGoal(@PathVariable Long id, Model model) {
		GoalDTO goal = goalService.getGoalById(id);
		model.addAttribute("goal", goal);
		model.addAttribute("goalSheets", goalSheetRepository.findAll());
		model.addAttribute("strategicObjectives", strategicObjectiveRepository.findByActiveTrueOrderByObjectiveNameAsc());
		model.addAttribute("okrs", okrRepository.findByActiveTrueOrderByObjectiveAsc());
		model.addAttribute("bscPerspectives", bscPerspectiveRepository.findAll());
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
	public ResponseEntity<GoalDTO> updateGoal(@PathVariable Long id, @RequestBody GoalDTO dto) {
		log.info("Request to update goal ID: {}", id);
		return ResponseEntity.ok(goalService.updateGoal(id, dto));
	}

	@PatchMapping("/{id}/progress")
	public ResponseEntity<Void> updateProgress(@PathVariable Long id, @RequestParam Double progressPercentage) {
		log.info("Request to update goal progress ID: {}", id);
		goalService.updateProgress(id, progressPercentage);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/deactivate")
	public ResponseEntity<Void> deactivateGoal(@PathVariable Long id) {
		log.info("Request to deactivate goal ID: {}", id);
		goalService.deactivateGoal(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activateGoal(@PathVariable Long id) {
		log.info("Request to activate goal ID: {}", id);
		goalService.activateGoal(id);
		return ResponseEntity.noContent().build();
	}
}
