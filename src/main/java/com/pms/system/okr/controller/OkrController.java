package com.pms.system.okr.controller;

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

import com.pms.system.department.service.DepartmentService;
import com.pms.system.okr.service.OkrService;
import com.pms.system.pms.dto.DepartmentDTO;
import com.pms.system.pms.dto.OkrDTO;
import com.pms.system.pms.entity.StrategicObjective;
import com.pms.system.pms.repository.StrategicObjectiveRepository;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/okrs")
@Slf4j
public class OkrController {

	private final OkrService okrService;
	private final StrategicObjectiveRepository strategicObjectiveRepository;
	private final DepartmentService departmentService;

	private static String DISPLAY_OKR_FORM = "okr/okr-form";
	private static String DISPLAY_OKR_LIST = "okr/okr-list";

	@GetMapping
	public String index() {
		return "redirect:/okrs/all";
	}

	@GetMapping("/form")
	public String showOkrForm(Model model) {
		log.info("Get the OKR form");
		OkrDTO okr = new OkrDTO();
		List<StrategicObjective> strategicObjectives = strategicObjectiveRepository.findByActiveTrueOrderByObjectiveNameAsc();
		List<DepartmentDTO> departments = departmentService.getAllDepartments();
		model.addAttribute("okr", okr);
		model.addAttribute("strategicObjectives", strategicObjectives);
		model.addAttribute("departments", departments);
		return DISPLAY_OKR_FORM;
	}

	@PostMapping("/save")
	public String saveOkr(@Valid @ModelAttribute("okr") OkrDTO okrDTO, BindingResult result,
			RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			log.info("error happened");
			List<StrategicObjective> strategicObjectives = strategicObjectiveRepository.findByActiveTrueOrderByObjectiveNameAsc();
			List<DepartmentDTO> departments = departmentService.getAllDepartments();
			redirectAttributes.addFlashAttribute("strategicObjectives", strategicObjectives);
			redirectAttributes.addFlashAttribute("departments", departments);
			redirectAttributes.addFlashAttribute("error", "There was some error encountered, try again!.");
			return DISPLAY_OKR_FORM;
		}

		if (okrDTO.getId() == null) {
			okrService.createOkr(okrDTO);
			redirectAttributes.addFlashAttribute("successMessage", "OKR created successfully.");
		} else {
			okrService.updateOkr(okrDTO.getId(), okrDTO);
			redirectAttributes.addFlashAttribute("successMessage", "OKR updated successfully.");
		}

		return "redirect:/okrs/all";
	}

	@GetMapping("/all")
	public String showAllOkrs(Model model) {
		log.info("Show all OKRs");
		List<OkrDTO> okrs = okrService.getAllOkrs();
		List<DepartmentDTO> departments = departmentService.getAllDepartments();
		model.addAttribute("okrs", okrs);
		model.addAttribute("departments", departments);
		model.addAttribute("okr", new OkrDTO());
		return DISPLAY_OKR_LIST;
	}

	@GetMapping("/active")
	public ResponseEntity<List<OkrDTO>> getActiveOkrs() {
		return ResponseEntity.ok(okrService.getActiveOkrs());
	}

	@GetMapping("/edit/{id}")
	public String editOkr(@PathVariable Long id, Model model) {
		OkrDTO okr = okrService.getOkrById(id);
		List<StrategicObjective> strategicObjectives = strategicObjectiveRepository.findByActiveTrueOrderByObjectiveNameAsc();
		List<DepartmentDTO> departments = departmentService.getAllDepartments();
		model.addAttribute("okr", okr);
		model.addAttribute("strategicObjectives", strategicObjectives);
		model.addAttribute("departments", departments);
		return DISPLAY_OKR_FORM;
	}

	@GetMapping("/code/{okrCode}")
	public ResponseEntity<OkrDTO> getOkrByCode(@PathVariable String okrCode) {
		return ResponseEntity.ok(okrService.getOkrByCode(okrCode));
	}

	@GetMapping("/strategic-objective/{strategicObjectiveId}")
	public ResponseEntity<List<OkrDTO>> getByStrategicObjectiveId(@PathVariable Long strategicObjectiveId) {
		return ResponseEntity.ok(okrService.getByStrategicObjectiveId(strategicObjectiveId));
	}

	@GetMapping("/department/{departmentId}")
	public ResponseEntity<List<OkrDTO>> getByDepartmentId(@PathVariable Long departmentId) {
		return ResponseEntity.ok(okrService.getByDepartmentId(departmentId));
	}

	@PutMapping("/{id}")
	public ResponseEntity<OkrDTO> updateOkr(@PathVariable Long id, @RequestBody OkrDTO dto) {
		log.info("Request to update OKR ID: {}", id);
		return ResponseEntity.ok(okrService.updateOkr(id, dto));
	}

	@PatchMapping("/{id}/progress")
	public ResponseEntity<Void> updateProgress(@PathVariable Long id, @RequestParam Double progressPercentage) {
		log.info("Request to update OKR progress ID: {}", id);
		okrService.updateProgress(id, progressPercentage);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/deactivate")
	public ResponseEntity<Void> deactivateOkr(@PathVariable Long id) {
		log.info("Request to deactivate OKR ID: {}", id);
		okrService.deactivateOkr(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activateOkr(@PathVariable Long id) {
		log.info("Request to activate OKR ID: {}", id);
		okrService.activateOkr(id);
		return ResponseEntity.noContent().build();
	}
}
