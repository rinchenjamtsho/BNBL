package com.pms.system.organization.service.impl;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.organization.service.OrganizationHierarchyService;
import com.pms.system.pms.dto.OrgChartDTO;
import com.pms.system.pms.entity.Employee;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OrganizationChartServiceImpl implements OrganizationHierarchyService {

	private final EmployeeRepository employeeRepository;

	@Override
	@Transactional(readOnly = true)
	public OrgChartDTO getOrganizationTree(Long employeeId) {

		Employee employee = employeeRepository.findById(employeeId)
				.orElseThrow(() -> new RuntimeException("Employee not found: " + employeeId));

		return buildTree(employee);
	}

	@Override
	@Transactional(readOnly = true)
	public OrgChartDTO getFullOrganizationTree() {

		Employee rootEmployee = employeeRepository.findFirstByManagerIsNull()
				.orElseThrow(() -> new RuntimeException("Root employee not found"));

		return buildTree(rootEmployee);
	}

	private OrgChartDTO buildTree(Employee employee) {

		List<Employee> subordinates = employeeRepository.findByManagerId(employee.getId());

		List<OrgChartDTO> children = subordinates.stream().map(this::buildTree).toList();

		return OrgChartDTO.builder()

				.employeeId(employee.getId())

				.employeeCode(employee.getEmployeeCode())

				.employeeName(employee.getEmployeeName())

				.designation(employee.getDesignation() != null ? employee.getDesignation().getDesignationName() : null)

				.department(employee.getDepartment() != null ? employee.getDepartment().getDepartmentName() : null)

				.managerId(employee.getManager() != null ? employee.getManager().getId() : null)

				.initials(getInitials(employee.getEmployeeName()))

				.directReportCount((long) subordinates.size())

				.children(children)

				.build();
	}

	private String getInitials(String name) {

		if (name == null || name.isBlank()) {
			return "";
		}

		return Arrays.stream(name.trim().split("\\s+")).limit(2)
				.map(word -> String.valueOf(Character.toUpperCase(word.charAt(0)))).collect(Collectors.joining());
	}
}
