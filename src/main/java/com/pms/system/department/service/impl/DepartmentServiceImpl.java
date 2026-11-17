package com.pms.system.department.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.department.service.DepartmentService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.DepartmentDTO;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DepartmentServiceImpl implements DepartmentService {

	private final EmployeeRepository employeeRepository;

	@Override
	public List<DepartmentDTO> getAllDepartments() {
		return employeeRepository.findDistinctDepartments().stream().map(department -> {
			DepartmentDTO dto = new DepartmentDTO();
			dto.setDepartmentCode(department.getDepartmentCode());
			dto.setDepartmentName(department.getDepartmentName());
			return dto;
		}).toList();
	}

	@Override
	public List<DepartmentDTO> getActiveDepartments() {
		return getAllDepartments();
	}

	@Override
	public DepartmentDTO getDepartmentByCode(String departmentCode) {
		return getAllDepartments().stream()
				.filter(department -> department.getDepartmentCode().equalsIgnoreCase(departmentCode))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Department not found with code: " + departmentCode));
	}
}
