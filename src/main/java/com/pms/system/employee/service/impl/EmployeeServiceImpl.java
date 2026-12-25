package com.pms.system.employee.service.impl;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.master.repository.DesignationGroupingRepository;
import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.DesignationGrouping;
import com.pms.system.pms.mapper.EmployeeMapper;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmployeeServiceImpl implements EmployeeService {

	private final EmployeeRepository employeeRepository;
	private final DesignationGroupingRepository designationGroupingRepository;
	private final EmployeeMapper employeeMapper;

	@Override
	public List<EmployeeDTO> getAllEmployees() {
		Map<String, DesignationGrouping> activeMappings = designationGroupingRepository.findAllByActiveTrue().stream()
				.filter(grouping -> grouping.getDesignationCode() != null
						&& !grouping.getDesignationCode().isBlank())
				.collect(Collectors.toMap(DesignationGrouping::getDesignationCode, Function.identity(), (first, duplicate) -> first));
		return employeeRepository.findAll().stream()
				.map(employee -> toDto(employee, activeMappings.get(employee.getDesignationCode())))
				.toList();
	}

	@Override
	public EmployeeDTO getEmployeeById(Long id) {
		Employee employee = employeeRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Employee not found: " + id));
		DesignationGrouping grouping = employee.getDesignationCode() == null ? null
				: designationGroupingRepository.findByDesignationCodeAndActiveTrue(employee.getDesignationCode()).orElse(null);
		return toDto(employee, grouping);
	}

	@Override
	public EmployeeDTO getEmployeeByCode(String employeeCode) {
		Employee employee = employeeRepository.findByEmployeeCodeIgnoreCase(employeeCode)
				.orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeCode));
		DesignationGrouping grouping = employee.getDesignationCode() == null ? null
				: designationGroupingRepository.findByDesignationCodeAndActiveTrue(employee.getDesignationCode()).orElse(null);
		return toDto(employee, grouping);
	}

	@Override
	public List<EmployeeDTO> getEmployeesByDepartment(String departmentCode) {
		return employeeRepository.findByDepartmentCodeIgnoreCase(departmentCode).stream()
				.map(employee -> {
					DesignationGrouping grouping = employee.getDesignationCode() == null ? null
							: designationGroupingRepository.findByDesignationCodeAndActiveTrue(employee.getDesignationCode())
									.orElse(null);
					return toDto(employee, grouping);
				}).toList();
	}

	private EmployeeDTO toDto(Employee employee, DesignationGrouping grouping) {
		EmployeeDTO dto = employeeMapper.toDto(employee);
		if (dto.getEmployeeGroupId() == null && grouping != null && grouping.getEmployeeGroup() != null) {
			dto.setEmployeeGroupId(grouping.getEmployeeGroup().getId());
			dto.setEmployeeGroupName(grouping.getEmployeeGroup().getGroupName());
		}
		return dto;
	}
}
