package com.pms.system.strategicobjective.controller;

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

import com.pms.system.pms.dto.BscPerspectiveDTO;
import com.pms.system.pms.dto.StrategicObjectiveDTO;
import com.pms.system.pms.repository.BscPerspectiveRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;
import com.pms.system.strategicobjective.service.StrategicObjectiveService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/strategic-objectives")
@Slf4j
public class StrategicObjectiveController {

	private final StrategicObjectiveService strategicObjectiveService;
	private final BscPerspectiveRepository bscPerspectiveRepository;

	private final PerformanceCycleRepository performanceCycleRepository;

	private final StrategicObjectiveRepository strategicObjectiveRepository;

	private static String DISPLAY_STRATEGIC_OBJECTIVE_FORM = "strategicobjective/strategic-objective-form";
	private static String DISPLAY_STRATEGIC_OBJECTIVE_LIST = "strategicobjective/strategic-objective-list";

	@GetMapping
	public String index() {
		return "redirect:/strategic-objectives/all";
	}

	@GetMapping("/form")
	public String showStrategicObjectiveForm(Model model) {
		log.info("Get the strategic objective form");
		StrategicObjectiveDTO objective = new StrategicObjectiveDTO();
		model.addAttribute("objective", objective);
		populateAlignmentOptions(model);
		return DISPLAY_STRATEGIC_OBJECTIVE_FORM;
	}

	@PostMapping("/save")
	public String saveStrategicObjective(@Valid @ModelAttribute("objective") StrategicObjectiveDTO objectiveDTO,
			BindingResult result, Model model, RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			populateAlignmentOptions(model);
			return DISPLAY_STRATEGIC_OBJECTIVE_FORM;
		}

		try {
			if (objectiveDTO.getId() == null) {
				strategicObjectiveService.createStrategicObjective(objectiveDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Strategic objective created successfully.");
			} else {
				strategicObjectiveService.updateStrategicObjective(objectiveDTO.getId(), objectiveDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Strategic objective updated successfully.");
			}
		} catch (IllegalArgumentException e) {
			populateAlignmentOptions(model);
			model.addAttribute("error", e.getMessage());
			return DISPLAY_STRATEGIC_OBJECTIVE_FORM;
		}

		return "redirect:/strategic-objectives/form";
	}

	@GetMapping("/all")
	public String showAllStrategicObjectives(Model model) {
		log.info("Show all strategic objectives");
		List<StrategicObjectiveDTO> objectives = strategicObjectiveService.getAllStrategicObjectives();
		model.addAttribute("objectives", objectives);
		return DISPLAY_STRATEGIC_OBJECTIVE_LIST;
	}

	@GetMapping("/active")
	public ResponseEntity<List<StrategicObjectiveDTO>> getActiveStrategicObjectives() {
		return ResponseEntity.ok(strategicObjectiveService.getActiveStrategicObjectives());
	}

	@GetMapping("/edit/{id}")
	public String editStrategicObjective(@PathVariable Long id, Model model) {
		StrategicObjectiveDTO objective = strategicObjectiveService.getStrategicObjectiveById(id);
		model.addAttribute("objective", objective);
		
		populateAlignmentOptions(model);
		return DISPLAY_STRATEGIC_OBJECTIVE_FORM;
	}

	private void populateAlignmentOptions(Model model) {
		List<BscPerspectiveDTO> perspectives = bscPerspectiveRepository.findByActiveTrueOrderByDisplayOrderAsc()
				.stream().map(p -> {
					BscPerspectiveDTO dto = new BscPerspectiveDTO();
					dto.setId(p.getId());
					dto.setPerspectiveCode(p.getPerspectiveCode());
					dto.setPerspectiveName(p.getPerspectiveName());
					dto.setDescription(p.getDescription());
					return dto;
				}).toList();
		model.addAttribute("bscPerspectives", perspectives);
		model.addAttribute("performanceCycles", performanceCycleRepository
				.findByActiveTrueOrderByPerformanceYearDescStartDateDesc());
		model.addAttribute("parentObjectives", strategicObjectiveRepository.findByActiveTrueOrderByObjectiveNameAsc());
	}

	@GetMapping("/code/{objectiveCode}")
	public ResponseEntity<StrategicObjectiveDTO> getStrategicObjectiveByCode(@PathVariable String objectiveCode) {
		return ResponseEntity.ok(strategicObjectiveService.getStrategicObjectiveByCode(objectiveCode));
	}

	@GetMapping("/bsc-perspective/{bscPerspectiveId}")
	public ResponseEntity<List<StrategicObjectiveDTO>> getByBscPerspectiveId(@PathVariable Long bscPerspectiveId) {
		return ResponseEntity.ok(strategicObjectiveService.getByBscPerspectiveId(bscPerspectiveId));
	}

	@GetMapping("/parent/{parentObjectiveId}")
	public ResponseEntity<List<StrategicObjectiveDTO>> getByParentObjectiveId(@PathVariable Long parentObjectiveId) {
		return ResponseEntity.ok(strategicObjectiveService.getByParentObjectiveId(parentObjectiveId));
	}

	@GetMapping("/by-level")
	public ResponseEntity<List<StrategicObjectiveDTO>> getByObjectiveLevelAndYear(
			@RequestParam String objectiveLevel, @RequestParam Integer targetYear) {
		return ResponseEntity.ok(strategicObjectiveService.getByObjectiveLevelAndYear(objectiveLevel, targetYear));
	}

	@GetMapping("/root")
	public ResponseEntity<List<StrategicObjectiveDTO>> getRootObjectives() {
		return ResponseEntity.ok(strategicObjectiveService.getRootObjectives());
	}

	@PutMapping("/{id}")
	public ResponseEntity<StrategicObjectiveDTO> updateStrategicObjective(@PathVariable Long id,
			@RequestBody StrategicObjectiveDTO dto) {
		log.info("Request to update strategic objective ID: {}", id);
		return ResponseEntity.ok(strategicObjectiveService.updateStrategicObjective(id, dto));
	}

	@PatchMapping("/{id}/deactivate")
	public ResponseEntity<Void> deactivateStrategicObjective(@PathVariable Long id) {
		log.info("Request to deactivate strategic objective ID: {}", id);
		strategicObjectiveService.deactivateStrategicObjective(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activateStrategicObjective(@PathVariable Long id) {
		log.info("Request to activate strategic objective ID: {}", id);
		strategicObjectiveService.activateStrategicObjective(id);
		return ResponseEntity.noContent().build();
	}
}
