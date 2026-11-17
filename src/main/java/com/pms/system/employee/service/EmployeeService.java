package com.pms.system.employee.service;

import java.util.List;

import com.pms.system.pms.dto.EmployeeDTO;

public interface EmployeeService {

	List<EmployeeDTO> getAllEmployees();

	EmployeeDTO getEmployeeById(Long id);

	EmployeeDTO getEmployeeByCode(String employeeCode);

	List<EmployeeDTO> getEmployeesByDepartment(String departmentCode);
	
}
