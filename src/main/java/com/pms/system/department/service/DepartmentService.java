package com.pms.system.department.service;

import java.util.List;

import com.pms.system.pms.dto.DepartmentDTO;

public interface DepartmentService {

	List<DepartmentDTO> getAllDepartments();

	List<DepartmentDTO> getActiveDepartments();

	DepartmentDTO getDepartmentByCode(String departmentCode);
}
