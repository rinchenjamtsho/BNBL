package com.pms.system.department.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.department.repository.DepartmentRepository;
import com.pms.system.department.service.DepartmentService;
import com.pms.system.pms.dto.DepartmentDTO;
import com.pms.system.pms.entity.Department;
import com.pms.system.pms.mapper.DepartmentMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class DepartmentServiceImpl implements DepartmentService {

	private final DepartmentRepository departmentRepository;

	private final DepartmentMapper departmentMapper;

	// =====================================================
	// CREATE DEPARTMENT
	// =====================================================

	@Override
	public DepartmentDTO createDepartment(DepartmentDTO dto) {

		log.info("Creating department: {}", dto.getDepartmentCode());

		// Check duplicate department code
		if (departmentRepository.existsByDepartmentCode(dto.getDepartmentCode())) {

			throw new RuntimeException("Department code already exists: " + dto.getDepartmentCode());
		}

		// Check duplicate department name
		if (departmentRepository.existsByDepartmentName(dto.getDepartmentName())) {

			throw new RuntimeException("Department name already exists: " + dto.getDepartmentName());
		}

		Department department = departmentMapper.toEntity(dto);

		// Default active status
		if (department.getActive() == null) {
			department.setActive(true);
		}

		Department savedDepartment = departmentRepository.save(department);

		log.info("Department created successfully. ID: {}", savedDepartment.getId());

		return departmentMapper.toDTO(savedDepartment);
	}

	// =====================================================
	// GET ALL DEPARTMENTS
	// =====================================================

	@Override
	@Transactional(readOnly = true)
	public List<DepartmentDTO> getAllDepartments() {

		return departmentRepository.findAll().stream().map(departmentMapper::toDTO).toList();
	}

	// =====================================================
	// GET ACTIVE DEPARTMENTS
	// =====================================================

	@Override
	@Transactional(readOnly = true)
	public List<DepartmentDTO> getActiveDepartments() {

		return departmentRepository.findByActiveTrueOrderByDepartmentNameAsc().stream().map(departmentMapper::toDTO)
				.toList();
	}

	// =====================================================
	// GET DEPARTMENT BY ID
	// =====================================================

	@Override
	@Transactional(readOnly = true)
	public DepartmentDTO getDepartmentById(Long id) {

		Department department = departmentRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Department not found with ID: " + id));

		return departmentMapper.toDTO(department);
	}

	// =====================================================
	// GET DEPARTMENT BY CODE
	// =====================================================

	@Override
	@Transactional(readOnly = true)
	public DepartmentDTO getDepartmentByCode(String departmentCode) {

		Department department = departmentRepository.findByDepartmentCode(departmentCode)
				.orElseThrow(() -> new RuntimeException("Department not found with code: " + departmentCode));

		return departmentMapper.toDTO(department);
	}

	// =====================================================
	// UPDATE DEPARTMENT
	// =====================================================

	@Override
	public DepartmentDTO updateDepartment(Long id, DepartmentDTO dto) {

		log.info("Updating department ID: {}", id);

		Department department = departmentRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Department not found with ID: " + id));

		/*
		 * Check department code duplicate only when code is being changed.
		 */
		if (dto.getDepartmentCode() != null
				&& !dto.getDepartmentCode().equalsIgnoreCase(department.getDepartmentCode())) {

			if (departmentRepository.existsByDepartmentCode(dto.getDepartmentCode())) {

				throw new RuntimeException("Department code already exists: " + dto.getDepartmentCode());
			}
		}

		/*
		 * Check department name duplicate only when name is being changed.
		 */
		if (dto.getDepartmentName() != null
				&& !dto.getDepartmentName().equalsIgnoreCase(department.getDepartmentName())) {

			if (departmentRepository.existsByDepartmentName(dto.getDepartmentName())) {

				throw new RuntimeException("Department name already exists: " + dto.getDepartmentName());
			}
		}

		departmentMapper.updateEntity(dto, department);

		Department updatedDepartment = departmentRepository.save(department);

		log.info("Department updated successfully. ID: {}", updatedDepartment.getId());

		return departmentMapper.toDTO(updatedDepartment);
	}

	// =====================================================
	// DEACTIVATE DEPARTMENT
	// =====================================================

	@Override
	public void deactivateDepartment(Long id) {

		Department department = departmentRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Department not found with ID: " + id));

		department.setActive(false);

		departmentRepository.save(department);

		log.info("Department deactivated successfully. ID: {}", id);
	}

	// =====================================================
	// ACTIVATE DEPARTMENT
	// =====================================================

	@Override
	public void activateDepartment(Long id) {

		Department department = departmentRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Department not found with ID: " + id));

		department.setActive(true);

		departmentRepository.save(department);

		log.info("Department activated successfully. ID: {}", id);
	}
}
