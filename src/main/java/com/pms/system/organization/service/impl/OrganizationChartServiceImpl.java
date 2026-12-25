package com.pms.system.organization.service.impl;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.organization.service.OrganizationHierarchyService;
import com.pms.system.organization.service.ReportingHierarchyResolver;
import com.pms.system.pms.dto.OrgChartDTO;
import com.pms.system.pms.entity.Employee;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OrganizationChartServiceImpl implements OrganizationHierarchyService {

	private final EmployeeRepository employeeRepository;
	private final ReportingHierarchyResolver hierarchyResolver;

	@Override
	@Transactional(readOnly = true)
	public OrgChartDTO getOrganizationTree(Long employeeId) {
		Employee employee = employeeRepository.findById(employeeId)
				.orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeId));
		List<Employee> employees = employeeRepository.findAll();
		Map<Long, Employee> managersByEmployee = hierarchyResolver.resolveManagers(employees);
		Map<Long, List<Employee>> reportsByManager = groupReportsByManager(employees, managersByEmployee);
		return buildTree(employee, managersByEmployee, reportsByManager, new HashSet<>());
	}

	@Override
	@Transactional(readOnly = true)
	public OrgChartDTO getFullOrganizationTree() {
		List<Employee> employees = employeeRepository.findAll().stream()
				.filter(employee -> employee.getId() != null)
				.sorted(employeeOrder())
				.toList();
		Map<Long, Employee> managersByEmployee = hierarchyResolver.resolveManagers(employees);
		Map<Long, List<Employee>> reportsByManager = groupReportsByManager(employees, managersByEmployee);
		Set<Long> visited = new HashSet<>();
		List<OrgChartDTO> roots = new ArrayList<>();
		employees.stream()
				.filter(employee -> managersByEmployee.get(employee.getId()) == null
						|| managersByEmployee.get(employee.getId()).getId().equals(employee.getId()))
				.forEach(employee -> roots.add(buildTree(employee, managersByEmployee, reportsByManager, visited)));
		employees.stream()
				.filter(employee -> !visited.contains(employee.getId()))
				.forEach(employee -> roots.add(buildTree(employee, managersByEmployee, reportsByManager, visited)));

		return OrgChartDTO.builder()
				.employeeName("Organization")
				.designation("Company-wide structure")
				.department("All departments")
				.initials("OR")
				.directReportCount((long) roots.size())
				.children(roots)
				.build();
	}

	private OrgChartDTO buildTree(Employee employee, Map<Long, Employee> managersByEmployee,
			Map<Long, List<Employee>> reportsByManager,
			Set<Long> visited) {
		if (!visited.add(employee.getId())) {
			return null;
		}
		List<OrgChartDTO> children = reportsByManager.getOrDefault(employee.getId(), List.of()).stream()
				.filter(subordinate -> !visited.contains(subordinate.getId()))
				.map(subordinate -> buildTree(subordinate, managersByEmployee, reportsByManager, visited))
				.filter(java.util.Objects::nonNull)
				.toList();
		return OrgChartDTO.builder()
				.employeeId(employee.getId())
				.employeeCode(employee.getEmployeeCode())
				.employeeName(employee.getEmployeeName())
				.designation(employee.getPositionJobTitle())
				.department(employee.getDepartment())
				.managerId(managersByEmployee.containsKey(employee.getId())
						? managersByEmployee.get(employee.getId()).getId() : null)
				.initials(getInitials(employee.getEmployeeName()))
				.directReportCount((long) children.size())
				.children(children)
				.build();
	}

	private Map<Long, List<Employee>> groupReportsByManager(List<Employee> employees,
			Map<Long, Employee> managersByEmployee) {
		Map<Long, List<Employee>> reportsByManager = new HashMap<>();
		employees.forEach(employee -> {
			Employee manager = managersByEmployee.get(employee.getId());
			if (manager != null && !employee.getId().equals(manager.getId())) {
				reportsByManager.computeIfAbsent(manager.getId(), key -> new ArrayList<>()).add(employee);
			}
		});
		reportsByManager.values().forEach(reports -> reports.sort(employeeOrder()));
		return reportsByManager;
	}

	private Comparator<Employee> employeeOrder() {
		return Comparator.comparing((Employee employee) -> value(employee.getDepartment()),
				String.CASE_INSENSITIVE_ORDER)
				.thenComparing(employee -> value(employee.getPositionJobTitle()), String.CASE_INSENSITIVE_ORDER)
				.thenComparing(employee -> value(employee.getEmployeeName()), String.CASE_INSENSITIVE_ORDER);
	}

	private String value(String value) {
		return value == null ? "" : value.trim();
	}

	private String getInitials(String name) {

		if (name == null || name.isBlank()) {
			return "";
		}

		return Arrays.stream(name.trim().split("\\s+")).limit(2)
				.map(word -> String.valueOf(Character.toUpperCase(word.charAt(0)))).collect(Collectors.joining());
	}
}
