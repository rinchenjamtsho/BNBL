package com.pms.system.organization.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.organization.dto.ReportingHierarchy;
import com.pms.system.organization.dto.ReportingHierarchyNode;
import com.pms.system.organization.service.ReportingHierarchyResolver;
import com.pms.system.organization.service.ReportingHierarchyService;
import com.pms.system.pms.entity.Employee;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReportingHierarchyServiceImpl implements ReportingHierarchyService {

	private final EmployeeRepository employeeRepository;
	private final ReportingHierarchyResolver hierarchyResolver;

	@Override
	@Transactional(readOnly = true)
	public ReportingHierarchy getReportingHierarchy(Long employeeId) {
		List<Employee> employees = employeeRepository.findAll();
		Map<Long, Employee> employeesById = hierarchyResolver.indexById(employees);
		Employee selectedEmployee = employeesById.get(employeeId);
		if (selectedEmployee == null) {
			throw new IllegalArgumentException("Employee not found: " + employeeId);
		}

		List<ReportingHierarchyNode> members = new ArrayList<>();
		Set<Long> visited = new HashSet<>();
		Employee current = selectedEmployee;
		String message = null;
		boolean circularReference = false;
		while (current != null) {
			if (!visited.add(current.getId())) {
				message = "A circular reporting relationship was detected; the hierarchy stops here.";
				circularReference = true;
				break;
			}
			members.add(toNode(current, employeeId));
			ReportingHierarchyResolver.Resolution resolution = hierarchyResolver.resolveManager(current, employeesById);
			if (resolution.manager() == null) {
				message = resolution.message();
				break;
			}
			current = resolution.manager();
		}
		Collections.reverse(members);
		return new ReportingHierarchy(members, message, circularReference);
	}

	private ReportingHierarchyNode toNode(Employee employee, Long selectedEmployeeId) {
		return new ReportingHierarchyNode(employee.getId(), employee.getEmployeeCode(), employee.getEmployeeName(),
				employee.getPositionJobTitle(), employee.getDepartment(), employee.getBranch(),
				employee.getId().equals(selectedEmployeeId));
	}
}
