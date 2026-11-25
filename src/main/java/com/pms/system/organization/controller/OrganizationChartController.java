package com.pms.system.organization.controller;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.pms.system.organization.service.OrganizationHierarchyService;
import com.pms.system.pms.dto.OrganizationDepartmentDTO;
import com.pms.system.pms.dto.OrgChartDTO;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/organization-chart")
public class OrganizationChartController {

	private final OrganizationHierarchyService organizationHierarchyService;

	@GetMapping
	public String viewOrganizationChart(Model model) {
		OrgChartDTO organization = organizationHierarchyService.getFullOrganizationTree();
		List<OrgChartDTO> roots = organization.getChildren() == null
				? List.of()
				: organization.getChildren();
		List<OrgChartDTO> employees = new ArrayList<>();
		roots.forEach(root -> addEmployees(root, employees));
		Map<String, List<OrgChartDTO>> employeesByDepartment = employees.stream()
				.collect(Collectors.groupingBy(employee -> departmentName(employee.getDepartment()),
						() -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER), Collectors.toList()));
		Map<Long, OrgChartDTO> employeesById = employees.stream()
				.filter(employee -> employee.getEmployeeId() != null)
				.collect(Collectors.toMap(OrgChartDTO::getEmployeeId, employee -> employee, (first, ignored) -> first));
		List<OrganizationDepartmentDTO> departmentGroups = employeesByDepartment.entrySet().stream()
				.map(entry -> {
					List<OrgChartDTO> members = entry.getValue().stream()
							.sorted(Comparator.comparing(employee -> value(employee.getEmployeeName()),
									String.CASE_INSENSITIVE_ORDER))
							.toList();
					OrgChartDTO head = findDepartmentHead(members, employeesById);
					return new OrganizationDepartmentDTO(entry.getKey(), members.size(), head, members);
				})
				.toList();
		List<String> departments = departmentGroups.stream()
				.map(OrganizationDepartmentDTO::getName)
				.filter(department -> !"Department not set".equals(department))
				.toList();

		model.addAttribute("departments", departments);
		model.addAttribute("employeeCount", employees.size());
		model.addAttribute("departmentCount", departments.size());
		model.addAttribute("departmentGroups", departmentGroups);
		model.addAttribute("departmentHeadCount", departmentGroups.stream()
				.filter(group -> group.getHead() != null)
				.count());
		return "organization/organization-chart";
	}

	private OrgChartDTO findDepartmentHead(List<OrgChartDTO> members, Map<Long, OrgChartDTO> employeesById) {
		return members.stream()
				.filter(employee -> employee.getEmployeeId() != null)
				.filter(employee -> members.stream().anyMatch(member ->
						Objects.equals(member.getManagerId(), employee.getEmployeeId())))
				.filter(employee -> {
					OrgChartDTO manager = employeesById.get(employee.getManagerId());
					return manager == null
							|| !departmentName(manager.getDepartment()).equalsIgnoreCase(
									departmentName(employee.getDepartment()));
				})
				.max(Comparator.comparingLong((OrgChartDTO employee) -> members.stream()
								.filter(member -> Objects.equals(member.getManagerId(), employee.getEmployeeId()))
								.count())
						.thenComparing(employee -> value(employee.getEmployeeName()),
								String.CASE_INSENSITIVE_ORDER.reversed()))
				.orElse(null);
	}

	private void addEmployees(OrgChartDTO employee, List<OrgChartDTO> employees) {
		employees.add(employee);
		if (employee.getChildren() != null) {
			employee.getChildren().forEach(child -> addEmployees(child, employees));
		}
	}

	private String departmentName(String department) {
		return department == null || department.isBlank() ? "Department not set" : department.trim();
	}

	private String value(String text) {
		return text == null ? "" : text.trim();
	}
}
