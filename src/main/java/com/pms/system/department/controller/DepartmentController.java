package com.pms.system.department.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import com.pms.system.department.service.DepartmentService;
import com.pms.system.pms.dto.DepartmentDTO;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/departments")
public class DepartmentController {

	private final DepartmentService departmentService;

	@GetMapping({ "", "/all" })
	public String getDepartmentsPage(Model model) {
		List<DepartmentDTO> departments = departmentService.getAllDepartments();
		model.addAttribute("departments", departments);
		model.addAttribute("totalDepartments", departments.size());
		return "department/department-lst-form";
	}

	@ResponseBody
	@GetMapping("/active")
	public ResponseEntity<List<DepartmentDTO>> getDepartments() {
		return ResponseEntity.ok(departmentService.getActiveDepartments());
	}

	@ResponseBody
	@GetMapping("/code/{departmentCode}")
	public ResponseEntity<DepartmentDTO> getDepartmentByCode(@PathVariable String departmentCode) {
		return ResponseEntity.ok(departmentService.getDepartmentByCode(departmentCode));
	}
}
