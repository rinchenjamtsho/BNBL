package com.pms.system.department.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.pms.system.department.service.DepartmentService;
import com.pms.system.pms.dto.DepartmentDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/departments")
public class DepartmentController {

	private final DepartmentService departmentService;

	// =====================================================
	// CREATE DEPARTMENT
	// =====================================================

	@PostMapping
	public ResponseEntity<DepartmentDTO> createDepartment(@RequestBody DepartmentDTO dto) {

		log.info("Request to create department: {}", dto.getDepartmentCode());

		DepartmentDTO saved = departmentService.createDepartment(dto);

		return ResponseEntity.status(HttpStatus.CREATED).body(saved);
	}

	// =====================================================
	// GET ALL DEPARTMENTS
	// =====================================================

	@GetMapping
	public ResponseEntity<List<DepartmentDTO>> getAllDepartments() {

		return ResponseEntity.ok(departmentService.getAllDepartments());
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

	@GetMapping("/{id}")
	public ResponseEntity<DepartmentDTO> getDepartmentById(@PathVariable Long id) {

		return ResponseEntity.ok(departmentService.getDepartmentById(id));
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
