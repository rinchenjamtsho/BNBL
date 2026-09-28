package com.pms.system.employee.service;

import java.util.List;

import com.pms.system.pms.dto.EmployeeDTO;

public interface EmployeeService {

	EmployeeDTO createEmployee(EmployeeDTO dto);

	List<EmployeeDTO> getAllEmployees();

	EmployeeDTO getEmployeeById(Long id);

	EmployeeDTO getEmployeeByCode(String employeeCode);

	EmployeeDTO updateEmployee(Long id, EmployeeDTO dto);

	void deleteEmployee(Long id);

	List<EmployeeDTO> getEmployeesByDepartment(Long departmentId);
	
	void deactivateEmployee(Long id);
	
}
