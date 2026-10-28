package com.pms.system.department.controller;

import java.util.List;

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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.department.service.DepartmentService;
import com.pms.system.pms.dto.DepartmentDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/departments")
public class DepartmentController {

	// call the repo and service
	private final DepartmentService departmentService;

	// set the form to variable
	private static String DISPLAY_DEPARTMENT_ENTIRY_FROM = "department/department-form";
	private static String DISPLAY_DEPARTMENT_LISTS_FROM = "department/department-lst-form";

	// show department form
	@GetMapping("/department-form")
	public String showDepartmentForm(Model model) {

		log.info("Get the department form");

		DepartmentDTO department = new DepartmentDTO();
		model.addAttribute("department", department);

		return DISPLAY_DEPARTMENT_ENTIRY_FROM;
	}

	// =====================================================
	// CREATE DEPARTMENT
	// =====================================================

	@PostMapping("/save")
	public String saveDepartment(@Valid @ModelAttribute("department") DepartmentDTO departmentDTO, BindingResult result,
			RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {

			log.info("error happened");
			redirectAttributes.addFlashAttribute("error", "There was some errot encountered, try again!.");
			return DISPLAY_DEPARTMENT_ENTIRY_FROM;
		}

		if (departmentDTO.getId() == null) {

			departmentService.createDepartment(departmentDTO);

			redirectAttributes.addFlashAttribute("successMessage", "Department created successfully.");

		} else {

			departmentService.updateDepartment(departmentDTO.getId(), departmentDTO);

			redirectAttributes.addFlashAttribute("successMessage", "Department updated successfully.");
		}

		return "redirect:/departments/department-form";
	}

	// =====================================================
	// GET ALL DEPARTMENTS
	// =====================================================

	@GetMapping("/all")
	public String showAllDepartments(Model model) {

		log.info("Show all the department");

		// list all the department
		List<DepartmentDTO> departments = departmentService.getAllDepartments();
		model.addAttribute("departments", departments);
		model.addAttribute("totalDepartments", departments.size());
		model.addAttribute("activeDepartments",
				departments.stream().filter(department -> Boolean.TRUE.equals(department.getActive())).count());
		model.addAttribute("inactiveDepartments",
				departments.stream().filter(department -> Boolean.FALSE.equals(department.getActive())).count());

		return DISPLAY_DEPARTMENT_LISTS_FROM;
	}

	// =====================================================
	// GET ACTIVE DEPARTMENTS
	// =====================================================

	@GetMapping("/active")
	public ResponseEntity<List<DepartmentDTO>> getActiveDepartments() {

		return ResponseEntity.ok(departmentService.getActiveDepartments());
	}

	// =====================================================
	// GET DEPARTMENT BY ID
	// =====================================================
	@GetMapping("/edit/{id}")
	public String editDepartment(@PathVariable Long id, Model model) {

		DepartmentDTO department = departmentService.getDepartmentById(id);

		model.addAttribute("department", department);

		return DISPLAY_DEPARTMENT_ENTIRY_FROM;
	}

	// =====================================================
	// GET DEPARTMENT BY CODE
	// =====================================================

	@GetMapping("/code/{departmentCode}")
	public ResponseEntity<DepartmentDTO> getDepartmentByCode(@PathVariable String departmentCode) {

		return ResponseEntity.ok(departmentService.getDepartmentByCode(departmentCode));
	}

	// =====================================================
	// UPDATE DEPARTMENT
	// =====================================================

	@PutMapping("/{id}")
	public ResponseEntity<DepartmentDTO> updateDepartment(@PathVariable Long id, @RequestBody DepartmentDTO dto) {

		log.info("Request to update department ID: {}", id);

		return ResponseEntity.ok(departmentService.updateDepartment(id, dto));
	}

	// =====================================================
	// DEACTIVATE DEPARTMENT
	// =====================================================

	@PatchMapping("/{id}/deactivate")
	public ResponseEntity<Void> deactivateDepartment(@PathVariable Long id) {

		log.info("Request to deactivate department ID: {}", id);

		departmentService.deactivateDepartment(id);

		return ResponseEntity.noContent().build();
	}

	// =====================================================
	// ACTIVATE DEPARTMENT
	// =====================================================

	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activateDepartment(@PathVariable Long id) {

		log.info("Request to activate department ID: {}", id);

		departmentService.activateDepartment(id);

		return ResponseEntity.noContent().build();
	}
}
