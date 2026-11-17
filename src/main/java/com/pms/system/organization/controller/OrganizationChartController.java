package com.pms.system.organization.controller;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.pms.system.organization.service.OrganizationHierarchyService;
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
		List<String> departments = employees.stream()
				.map(OrgChartDTO::getDepartment)
				.filter(department -> department != null && !department.isBlank())
				.map(String::trim)
				.distinct()
				.sorted(String.CASE_INSENSITIVE_ORDER)
				.toList();

		model.addAttribute("organizationRoots", roots);
		model.addAttribute("departments", departments);
		model.addAttribute("employeeCount", employees.size());
		model.addAttribute("departmentCount", departments.size());
		model.addAttribute("managerCount", employees.stream()
				.filter(employee -> employee.getDirectReportCount() != null
						&& employee.getDirectReportCount() > 0)
				.count());
		return "organization/organization-chart";
	}

	private void addEmployees(OrgChartDTO employee, List<OrgChartDTO> employees) {
		employees.add(employee);
		if (employee.getChildren() != null) {
			employee.getChildren().forEach(child -> addEmployees(child, employees));
		}
	}
}
