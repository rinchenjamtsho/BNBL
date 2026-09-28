package com.pms.system.department.service;

import java.util.List;

import com.pms.system.pms.dto.DepartmentDTO;

public interface DepartmentService {

	DepartmentDTO createDepartment(DepartmentDTO dto);

	List<DepartmentDTO> getAllDepartments();

	List<DepartmentDTO> getActiveDepartments();

	DepartmentDTO getDepartmentById(Long id);

	DepartmentDTO getDepartmentByCode(String departmentCode);

	DepartmentDTO updateDepartment(Long id, DepartmentDTO dto);

	void deactivateDepartment(Long id);

	void activateDepartment(Long id);
}
