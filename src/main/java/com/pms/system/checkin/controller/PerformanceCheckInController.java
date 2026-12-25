package com.pms.system.checkin.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.checkin.service.PerformanceCheckInService;
import com.pms.system.enums.CheckInType;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.dto.PerformanceCheckInDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/performance-check-ins")
@Slf4j
public class PerformanceCheckInController {

	private static final String GOAL_SHEETS_MODEL_ATTRIBUTE = "goalSheets";
	private static final String CHECK_IN_TYPES_MODEL_ATTRIBUTE = "checkInTypes";

	private final PerformanceCheckInService performanceCheckInService;
	private final GoalSheetService goalSheetService;

	private static final String DISPLAY_CHECK_IN_FORM = "checkin/check-in-form";
	private static final String DISPLAY_CHECK_IN_LIST = "checkin/check-in-list";

	@GetMapping
	public String index() {
		return "redirect:/performance-check-ins/all";
	}

	@GetMapping("/form")
	public String showCheckInForm(Model model) {
		log.info("Get the performance check-in form");
		List<GoalSheetDTO> goalSheets = goalSheetService.getAllGoalSheets();
		PerformanceCheckInDTO checkIn = new PerformanceCheckInDTO();
		model.addAttribute(GOAL_SHEETS_MODEL_ATTRIBUTE, goalSheets);
		model.addAttribute(CHECK_IN_TYPES_MODEL_ATTRIBUTE, CheckInType.values());
		model.addAttribute("checkIn", checkIn);
		return DISPLAY_CHECK_IN_FORM;
	}

	@PostMapping("/save")
	public String saveCheckIn(@Valid @ModelAttribute("checkIn") PerformanceCheckInDTO checkInDTO, BindingResult result,
			Model model, RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			log.info("error happened");
			model.addAttribute(GOAL_SHEETS_MODEL_ATTRIBUTE, goalSheetService.getAllGoalSheets());
			model.addAttribute(CHECK_IN_TYPES_MODEL_ATTRIBUTE, CheckInType.values());
			model.addAttribute("error", "Please correct the highlighted check-in details.");
			return DISPLAY_CHECK_IN_FORM;
		}

		if (checkInDTO.getId() == null) {
			performanceCheckInService.createPerformanceCheckIn(checkInDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Performance check-in created successfully.");
		} else {
			performanceCheckInService.updatePerformanceCheckIn(checkInDTO.getId(), checkInDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Performance check-in updated successfully.");
		}

		return "redirect:/performance-check-ins/all";
	}

	@GetMapping("/all")
	public String showAllCheckIns(Model model) {
		log.info("Show all performance check-ins");
		List<PerformanceCheckInDTO> checkIns = performanceCheckInService.getAllPerformanceCheckIns();
		model.addAttribute("checkIns", checkIns);
		return DISPLAY_CHECK_IN_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editCheckIn(@PathVariable Long id, Model model) {
		PerformanceCheckInDTO checkIn = performanceCheckInService.getPerformanceCheckInById(id);
		List<GoalSheetDTO> goalSheets = goalSheetService.getAllGoalSheets();
		model.addAttribute("checkIn", checkIn);
		model.addAttribute(GOAL_SHEETS_MODEL_ATTRIBUTE, goalSheets);
		model.addAttribute(CHECK_IN_TYPES_MODEL_ATTRIBUTE, CheckInType.values());
		return DISPLAY_CHECK_IN_FORM;
	}

	@GetMapping("/code/{checkInCode}")
	public ResponseEntity<PerformanceCheckInDTO> getPerformanceCheckInByCode(@PathVariable String checkInCode) {
		return ResponseEntity.ok(performanceCheckInService.getPerformanceCheckInByCode(checkInCode));
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<PerformanceCheckInDTO>> getByEmployeeId(@PathVariable Long employeeId) {
		return ResponseEntity.ok(performanceCheckInService.getByEmployeeId(employeeId));
	}

	@GetMapping("/supervisor/{supervisorId}")
	public ResponseEntity<List<PerformanceCheckInDTO>> getBySupervisorId(@PathVariable Long supervisorId) {
		return ResponseEntity.ok(performanceCheckInService.getBySupervisorId(supervisorId));
	}

	@GetMapping("/goal-sheet/{goalSheetId}")
	public ResponseEntity<List<PerformanceCheckInDTO>> getByGoalSheetId(@PathVariable Long goalSheetId) {
		return ResponseEntity.ok(performanceCheckInService.getByGoalSheetId(goalSheetId));
	}

	@GetMapping("/goal/{goalId}")
	public ResponseEntity<List<PerformanceCheckInDTO>> getByGoalId(@PathVariable Long goalId) {
		return ResponseEntity.ok(performanceCheckInService.getByGoalId(goalId));
	}

	@GetMapping("/type/{checkInType}")
	public ResponseEntity<List<PerformanceCheckInDTO>> getByCheckInType(@PathVariable CheckInType checkInType) {
		return ResponseEntity.ok(performanceCheckInService.getByCheckInType(checkInType));
	}

	@PutMapping("/{id}")
	public ResponseEntity<PerformanceCheckInDTO> updatePerformanceCheckIn(@PathVariable Long id,
			@Valid @RequestBody PerformanceCheckInDTO dto) {
		log.info("Request to update performance check-in ID: {}", id);
		return ResponseEntity.ok(performanceCheckInService.updatePerformanceCheckIn(id, dto));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deletePerformanceCheckIn(@PathVariable Long id) {
		log.info("Request to delete performance check-in ID: {}", id);
		performanceCheckInService.deletePerformanceCheckIn(id);
		return ResponseEntity.noContent().build();
	}
}
