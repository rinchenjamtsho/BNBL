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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.organization.entity.OrganizationAssignment;
import com.pms.system.organization.entity.OrganizationRole;
import com.pms.system.organization.service.OrganizationChartManagementService;
import com.pms.system.organization.service.OrganizationHierarchyService;
import com.pms.system.pms.dto.OrganizationDepartmentDTO;
import com.pms.system.pms.dto.OrgChartDTO;
import com.pms.system.pms.entity.Employee;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/organization-chart")
public class OrganizationChartController {

	private final OrganizationHierarchyService organizationHierarchyService;
	private final OrganizationChartManagementService organizationChartManagementService;

	@GetMapping
	public String viewOrganizationChart(@RequestParam(required = false) Long editEmployeeId, Model model) {
		List<Employee> employeeOptions = organizationChartManagementService.getEmployees();
		List<OrganizationAssignment> assignments = organizationChartManagementService.getAssignments();
		boolean customStructure = !assignments.isEmpty();
		List<OrgChartDTO> roots;
		if (customStructure) {
			roots = organizationChartManagementService.getDesignedOrganizationTree();
		} else {
			OrgChartDTO organization = organizationHierarchyService.getFullOrganizationTree();
			roots = organization.getChildren() == null ? List.of() : organization.getChildren();
		}
		List<OrgChartDTO> chartMembers = new ArrayList<>();
		roots.forEach(root -> addEmployees(root, chartMembers));
		List<String> departments = chartMembers.stream()
				.map(OrgChartDTO::getDepartment)
				.filter(department -> department != null && !department.isBlank())
				.map(String::trim)
				.distinct()
				.sorted(String.CASE_INSENSITIVE_ORDER)
				.toList();

		OrganizationAssignment selectedAssignment = editEmployeeId == null
				? null
				: assignments.stream()
						.filter(assignment -> assignment.getEmployeeId().equals(editEmployeeId))
						.findFirst()
						.orElse(null);
		model.addAttribute("organizationRoots", roots);
		model.addAttribute("organizationMembers", chartMembers);
		model.addAttribute("employeeOptions", employeeOptions);
		model.addAttribute("departments", departments);
		model.addAttribute("employeeCount", chartMembers.size());
		model.addAttribute("assignedEmployeeCount", assignments.size());
		model.addAttribute("unassignedEmployeeCount", Math.max(0, employeeOptions.size() - assignments.size()));
		model.addAttribute("customStructure", customStructure);
		model.addAttribute("departmentCount", departments.size());
		model.addAttribute("managerCount", chartMembers.stream()
				.filter(employee -> employee.getDirectReportCount() != null
						&& employee.getDirectReportCount() > 0)
				.count());
		model.addAttribute("organizationRoles", OrganizationRole.values());
		model.addAttribute("editEmployeeId", editEmployeeId);
		model.addAttribute("selectedRole", selectedAssignment == null ? null : selectedAssignment.getRole().name());
		model.addAttribute("selectedManagerId",
				selectedAssignment == null ? null : selectedAssignment.getReportsToEmployeeId());
		model.addAttribute("hasSelectedAssignment", selectedAssignment != null);
		return "organization/organization-chart";
	}

	@PostMapping("/assignments")
	public String saveAssignment(@RequestParam Long employeeId,
			@RequestParam(required = false) OrganizationRole role,
			@RequestParam(required = false) Long reportsToEmployeeId,
			RedirectAttributes redirectAttributes) {
		try {
			organizationChartManagementService.saveAssignment(employeeId, role, reportsToEmployeeId);
			redirectAttributes.addFlashAttribute("successMessage", "Organization chart assignment saved.");
		} catch (IllegalArgumentException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
		}
		return "redirect:/organization-chart?editEmployeeId=" + employeeId;
	}

	@PostMapping("/assignments/{employeeId}/delete")
	public String deleteAssignment(@PathVariable Long employeeId, RedirectAttributes redirectAttributes) {
		try {
			organizationChartManagementService.deleteAssignment(employeeId);
			redirectAttributes.addFlashAttribute("successMessage", "Organization chart assignment removed.");
		} catch (IllegalArgumentException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
		}
		return "redirect:/organization-chart?editEmployeeId=" + employeeId;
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
