package com.pms.system.goalsheet.controller;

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

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.repository.PerformanceCycleRepository;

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
			RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			log.info("error happened");
			redirectAttributes.addFlashAttribute("error", "There was some error encountered, try again!.");
			return DISPLAY_GOAL_SHEET_FORM;
		}

		if (goalSheetDTO.getId() == null) {
			goalSheetService.createGoalSheet(goalSheetDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Goal sheet created successfully.");
		} else {
			goalSheetService.updateGoalSheet(goalSheetDTO.getId(), goalSheetDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Goal sheet updated successfully.");
		}

		return "redirect:/goal-sheets/form";
	}

	@GetMapping("/all")
	public String showAllGoalSheets(Model model) {
		log.info("Show all goal sheets");
		List<GoalSheetDTO> goalSheets = goalSheetService.getAllGoalSheets();
		model.addAttribute("goalSheets", goalSheets);
		return DISPLAY_GOAL_SHEET_LIST;
	}

	@GetMapping("/active")
	public ResponseEntity<List<GoalSheetDTO>> getActiveGoalSheets() {
		return ResponseEntity.ok(goalSheetService.getActiveGoalSheets());
	}

	@GetMapping("/edit/{id}")
	public String editGoalSheet(@PathVariable Long id, Model model) {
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
	public ResponseEntity<GoalSheetDTO> updateGoalSheet(@PathVariable Long id, @RequestBody GoalSheetDTO dto) {
		log.info("Request to update goal sheet ID: {}", id);
		return ResponseEntity.ok(goalSheetService.updateGoalSheet(id, dto));
	}

	@PatchMapping("/{id}/submit")
	public ResponseEntity<Void> submitGoalSheet(@PathVariable Long id) {
		log.info("Request to submit goal sheet ID: {}", id);
		goalSheetService.submitGoalSheet(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/approve")
	public ResponseEntity<Void> approveGoalSheet(@PathVariable Long id, @RequestParam String comments) {
		log.info("Request to approve goal sheet ID: {}", id);
		goalSheetService.approveGoalSheet(id, comments);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/request-revision")
	public ResponseEntity<Void> requestRevision(@PathVariable Long id, @RequestParam String comments) {
		log.info("Request to revision for goal sheet ID: {}", id);
		goalSheetService.requestRevision(id, comments);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/accept")
	public ResponseEntity<Void> acceptGoalSheet(@PathVariable Long id) {
		log.info("Request to accept goal sheet ID: {}", id);
		goalSheetService.acceptGoalSheet(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/extend-deadline")
	public ResponseEntity<Void> extendDeadline(@PathVariable Long id, @RequestParam String newDeadline) {
		log.info("Request to extend deadline for goal sheet ID: {}", id);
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
}
