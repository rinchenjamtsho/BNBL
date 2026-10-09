package com.pms.system.employee.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.department.repository.DepartmentRepository;
import com.pms.system.designation.repository.DesignationRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.enums.EmploymentStatus;
import com.pms.system.master.repository.DesignationGroupingRepository;
import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.pms.entity.Department;
import com.pms.system.pms.entity.Designation;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeGroup;
import com.pms.system.pms.mapper.EmployeeMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class EmployeeServiceImpl implements EmployeeService {

	private final EmployeeRepository employeeRepository;

	private final DepartmentRepository departmentRepository;
	private final DesignationRepository designationRepository;
	private final DesignationGroupingRepository designationGroupingRepository;

	private final EmployeeMapper employeeMapper;

	// =====================================================
	// CREATE EMPLOYEE
	// =====================================================

	@Override
	@Transactional
	public EmployeeDTO createEmployee(EmployeeDTO dto) {

		log.info("Creating employee: {}", dto.getEmployeeCode());

		// =====================================================
		// VALIDATE DUPLICATES
		// =====================================================

		if (employeeRepository.existsByEmployeeCode(dto.getEmployeeCode())) {
			throw new RuntimeException("Employee code already exists: " + dto.getEmployeeCode());
		}

		if (dto.getEmail() != null && !dto.getEmail().isBlank() && employeeRepository.existsByEmail(dto.getEmail())) {

			throw new RuntimeException("Email already exists: " + dto.getEmail());
		}

		// =====================================================
		// LOAD DEPARTMENT
		// =====================================================

		Department department = departmentRepository.findById(dto.getDepartmentId())
				.orElseThrow(() -> new RuntimeException("Department not found: " + dto.getDepartmentId()));

		// =====================================================
		// LOAD DESIGNATION
		// =====================================================

		Designation designation = designationRepository.findById(dto.getDesignationId())
				.orElseThrow(() -> new RuntimeException("Designation not found: " + dto.getDesignationId()));

		// =====================================================
		// LOAD EMPLOYEE GROUP
		// =====================================================

		EmployeeGroup employeeGroup = designationGroupingRepository.findByDesignationIdAndActiveTrue(designation.getId())
				.map(com.pms.system.pms.entity.DesignationGrouping::getEmployeeGroup)
				.orElseThrow(() -> new IllegalStateException("No active Group A/B/C/D mapping exists for designation "
						+ designation.getDesignationName() + ". Configure the Designation Grouping Master first."));

		// =====================================================
		// LOAD REPORTING MANAGER
		// =====================================================

		Employee manager = null;

		if (dto.getManagerId() != null) {

			manager = employeeRepository.findById(dto.getManagerId())
					.orElseThrow(() -> new RuntimeException("Reporting Manager not found: " + dto.getManagerId()));
		}

		// =====================================================
		// DTO -> ENTITY
		// =====================================================

		Employee employee = employeeMapper.toEntity(dto);

		employee.setDepartment(department);
		employee.setDesignation(designation);
		employee.setEmployeeGroup(employeeGroup);
		employee.setManager(manager);

		// =====================================================
		// DEFAULT VALUES
		// =====================================================

		if (employee.getEmploymentStatus() == null) {
			employee.setEmploymentStatus(EmploymentStatus.ACTIVE);
		}

		// =====================================================
		// SAVE
		// =====================================================

		Employee savedEmployee = employeeRepository.save(employee);

		log.info("Employee created successfully. ID: {}", savedEmployee.getId());

		return employeeMapper.toDto(savedEmployee);
	}

	// =====================================================
	// UPDATE EMPLOYEE
	// =====================================================

	@Override
	public EmployeeDTO updateEmployee(Long id, EmployeeDTO dto) {

		log.info("Updating employee ID: {}", id);

		Employee employee = employeeRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Employee not found: " + id));

		// Change department if supplied
		if (dto.getDepartmentId() != null) {

			Department department = departmentRepository.findById(dto.getDepartmentId())
					.orElseThrow(() -> new RuntimeException("Department not found: " + dto.getDepartmentId()));

			employee.setDepartment(department);
		}

		// =====================================================
		// LOAD DESIGNATION
		// =====================================================

		if (dto.getDesignationId() != null) {
			
			Designation designation = designationRepository.findById(dto.getDesignationId())
					.orElseThrow(() -> new RuntimeException("Designation not found: " + dto.getDesignationId()));

			employee.setDesignation(designation);
		}

		// =====================================================
		// LOAD EMPLOYEE GROUP
		// =====================================================

		Designation employeeDesignation = employee.getDesignation();
		if (employeeDesignation == null) {
			throw new IllegalStateException("Assign a designation before assigning a performance group.");
		}
		EmployeeGroup employeeGroup = designationGroupingRepository.findByDesignationIdAndActiveTrue(employeeDesignation.getId())
				.map(com.pms.system.pms.entity.DesignationGrouping::getEmployeeGroup)
				.orElseThrow(() -> new IllegalStateException("No active Group A/B/C/D mapping exists for designation "
						+ employeeDesignation.getDesignationName() + ". Configure the Designation Grouping Master first."));
		employee.setEmployeeGroup(employeeGroup);

		// =====================================================
		// LOAD REPORTING MANAGER
		// =====================================================

		Employee manager = null;

		if (dto.getManagerId() != null) {

			manager = employeeRepository.findById(dto.getManagerId())
					.orElseThrow(() -> new RuntimeException("Reporting Manager not found: " + dto.getManagerId()));
			
			employee.setManager(manager);
		}

		
		employee.setEmployeeName(dto.getEmployeeName());
		employee.setEmail(dto.getEmail());
		employee.setMobileNumber(dto.getMobileNumber());
		employee.setDateOfJoining(dto.getDateOfJoining());
		
		
		Employee updatedEmployee = employeeRepository.save(employee);

		log.info("Employee updated successfully. ID: {}", updatedEmployee.getId());

		return employeeMapper.toDto(updatedEmployee);
	}

	// =====================================================
	// GET ALL EMPLOYEES
	// =====================================================

	@Override
	@Transactional(readOnly = true)
	public List<EmployeeDTO> getAllEmployees() {

		return employeeRepository.findAll().stream().map(employeeMapper::toDto).toList();
	}

	// =====================================================
	// GET EMPLOYEE BY ID
	// =====================================================

	@Override
	@Transactional(readOnly = true)
	public EmployeeDTO getEmployeeById(Long id) {

		Employee employee = employeeRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Employee not found: " + id));

		return employeeMapper.toDto(employee);
	}

	// =====================================================
	// GET EMPLOYEE BY CODE
	// =====================================================

	@Override
	@Transactional(readOnly = true)
	public EmployeeDTO getEmployeeByCode(String employeeCode) {

		Employee employee = employeeRepository.findByEmployeeCode(employeeCode)
				.orElseThrow(() -> new RuntimeException("Employee not found: " + employeeCode));

		return employeeMapper.toDto(employee);
	}

	// =====================================================
	// DEACTIVATE EMPLOYEE
	// =====================================================

	@Override
	public void deactivateEmployee(Long id) {

		Employee employee = employeeRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Employee not found: " + id));

		employee.setEmploymentStatus(EmploymentStatus.INACTIVE);

		employeeRepository.save(employee);

		log.info("Employee deactivated. ID: {}", id);
	}

	// =====================================================
	// GET EMPLOYEES BY DEPARTMENT
	// =====================================================

	@Override
	@Transactional(readOnly = true)
	public List<EmployeeDTO> getEmployeesByDepartment(Long departmentId) {

		return employeeRepository.findByDepartmentId(departmentId).stream().map(employeeMapper::toDto).toList();
	}

	@Override
	public void deleteEmployee(Long id) {
		// TODO Auto-generated method stub

	}

}
