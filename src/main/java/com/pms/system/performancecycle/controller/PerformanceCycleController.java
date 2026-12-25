package com.pms.system.performancecycle.controller;

import java.util.ArrayList;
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

import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.performancecycle.service.PerformanceCycleService;
import com.pms.system.pms.dto.PerformanceCycleAppraisalPeriodDTO;
import com.pms.system.pms.dto.PerformanceCycleDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/performance-cycles")
@Slf4j
public class PerformanceCycleController {

	private final PerformanceCycleService performanceCycleService;

	private static String DISPLAY_PERFORMANCE_CYCLE_FORM = "performancecycle/performance-cycle-form";
	private static String DISPLAY_PERFORMANCE_CYCLE_LIST = "performancecycle/performance-cycle-list";

	@GetMapping
	public String index() {
		return "redirect:/performance-cycles/all";
	}

	@GetMapping("/form")
	public String showPerformanceCycleForm(Model model) {
		log.info("Get the performance cycle form");
		PerformanceCycleDTO cycle = new PerformanceCycleDTO();
		ensureAppraisalPeriodSlots(cycle);
		model.addAttribute("cycle", cycle);
		return DISPLAY_PERFORMANCE_CYCLE_FORM;
	}

	@PostMapping("/save")
	public String savePerformanceCycle(@Valid @ModelAttribute("cycle") PerformanceCycleDTO cycleDTO, BindingResult result,
			RedirectAttributes redirectAttributes, Model model) {

		if (result.hasErrors()) {
			ensureAppraisalPeriodSlots(cycleDTO);
			model.addAttribute("error", "There was some error encountered, try again.");
			return DISPLAY_PERFORMANCE_CYCLE_FORM;
		}

		try {
			if (cycleDTO.getId() == null) {
				performanceCycleService.createPerformanceCycle(cycleDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Performance cycle created successfully.");
			} else {
				performanceCycleService.updatePerformanceCycle(cycleDTO.getId(), cycleDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Performance cycle updated successfully.");
			}
		} catch (IllegalArgumentException e) {
			ensureAppraisalPeriodSlots(cycleDTO);
			model.addAttribute("error", e.getMessage());
			return DISPLAY_PERFORMANCE_CYCLE_FORM;
		}

		return "redirect:/performance-cycles/form";
	}

	@GetMapping("/all")
	public String showAllPerformanceCycles(Model model) {
		log.info("Show all performance cycles");
		List<PerformanceCycleDTO> cycles = performanceCycleService.getAllPerformanceCycles();
		model.addAttribute("cycles", cycles);
		return DISPLAY_PERFORMANCE_CYCLE_LIST;
	}

	@GetMapping("/active")
	public ResponseEntity<List<PerformanceCycleDTO>> getActivePerformanceCycles() {
		return ResponseEntity.ok(performanceCycleService.getActivePerformanceCycles());
	}

	@GetMapping("/edit/{id}")
	public String editPerformanceCycle(@PathVariable Long id, Model model) {
		PerformanceCycleDTO cycle = performanceCycleService.getPerformanceCycleById(id);
		ensureAppraisalPeriodSlots(cycle);
		model.addAttribute("cycle", cycle);
		return DISPLAY_PERFORMANCE_CYCLE_FORM;
	}

	private void ensureAppraisalPeriodSlots(PerformanceCycleDTO cycle) {
		cycle.setAppraisalPeriods(cycle.getAppraisalPeriods() == null
				? new ArrayList<>()
				: new ArrayList<>(cycle.getAppraisalPeriods()));
		if (cycle.getAppraisalPeriods().size() > 1) {
			cycle.setAppraisalPeriods(new ArrayList<>(cycle.getAppraisalPeriods().subList(0, 1)));
		}
		if (cycle.getAppraisalPeriods().isEmpty()) {
			cycle.getAppraisalPeriods().add(new PerformanceCycleAppraisalPeriodDTO());
		}
	}

	@GetMapping("/code/{cycleCode}")
	public ResponseEntity<PerformanceCycleDTO> getPerformanceCycleByCode(@PathVariable String cycleCode) {
		return ResponseEntity.ok(performanceCycleService.getPerformanceCycleByCode(cycleCode));
	}

	@GetMapping("/year/{performanceYear}")
	public ResponseEntity<List<PerformanceCycleDTO>> getByPerformanceYear(@PathVariable Integer performanceYear) {
		return ResponseEntity.ok(performanceCycleService.getByPerformanceYear(performanceYear));
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<PerformanceCycleDTO> getByStatus(@PathVariable PerformanceCycleStatus status) {
		return ResponseEntity.ok(performanceCycleService.getByStatus(status));
	}

	@PutMapping("/{id}")
	public ResponseEntity<PerformanceCycleDTO> updatePerformanceCycle(@PathVariable Long id,
			@RequestBody PerformanceCycleDTO dto) {
		log.info("Request to update performance cycle ID: {}", id);
		return ResponseEntity.ok(performanceCycleService.updatePerformanceCycle(id, dto));
	}

	@PatchMapping("/{id}/status")
	public ResponseEntity<Void> updateStatus(@PathVariable Long id, @RequestParam PerformanceCycleStatus status) {
		log.info("Request to update performance cycle status ID: {}", id);
		performanceCycleService.updateStatus(id, status);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/deactivate")
	public ResponseEntity<Void> deactivatePerformanceCycle(@PathVariable Long id) {
		log.info("Request to deactivate performance cycle ID: {}", id);
		performanceCycleService.deactivatePerformanceCycle(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activatePerformanceCycle(@PathVariable Long id) {
		log.info("Request to activate performance cycle ID: {}", id);
		performanceCycleService.activatePerformanceCycle(id);
		return ResponseEntity.noContent().build();
	}
}
