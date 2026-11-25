package com.pms.system.organization.service.impl;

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
import com.pms.system.organization.entity.OrganizationAssignment;
import com.pms.system.organization.entity.OrganizationRole;
import com.pms.system.organization.repository.OrganizationAssignmentRepository;
import com.pms.system.organization.service.OrganizationChartManagementService;
import com.pms.system.pms.dto.OrgChartDTO;
import com.pms.system.pms.entity.Employee;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OrganizationChartManagementServiceImpl implements OrganizationChartManagementService {

	private final EmployeeRepository employeeRepository;
	private final OrganizationAssignmentRepository assignmentRepository;

	@Override
	@Transactional(readOnly = true)
	public List<Employee> getEmployees() {
		return employeeRepository.findAll().stream()
				.filter(employee -> employee.getId() != null)
				.sorted(employeeOrder())
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<OrganizationAssignment> getAssignments() {
		return assignmentRepository.findAllByOrderByEmployeeIdAsc();
	}

	@Override
	@Transactional(readOnly = true)
	public List<OrgChartDTO> getDesignedOrganizationTree() {
		List<OrganizationAssignment> assignments = assignmentRepository.findAllByOrderByEmployeeIdAsc();
		Map<Long, Employee> employeesById = employeeRepository.findAll().stream()
				.filter(employee -> employee.getId() != null)
				.collect(Collectors.toMap(Employee::getId, employee -> employee));
		Map<Long, List<OrganizationAssignment>> childrenByParent = new HashMap<>();
		assignments.stream()
				.filter(assignment -> assignment.getReportsToEmployeeId() != null)
				.forEach(assignment -> childrenByParent
						.computeIfAbsent(assignment.getReportsToEmployeeId(), key -> new ArrayList<>())
						.add(assignment));
		childrenByParent.values().forEach(children -> children.sort(Comparator.comparing(
				assignment -> employeeName(employeesById.get(assignment.getEmployeeId())),
				String.CASE_INSENSITIVE_ORDER)));

		Set<Long> visited = new HashSet<>();
		return assignments.stream()
				.filter(assignment -> assignment.getRole() == OrganizationRole.CEO)
				.map(assignment -> buildTree(assignment, employeesById, childrenByParent, visited))
				.filter(java.util.Objects::nonNull)
				.toList();
	}

	@Override
	@Transactional
	public void saveAssignment(Long employeeId, OrganizationRole role, Long reportsToEmployeeId) {
		if (employeeId == null || role == null) {
			throw new IllegalArgumentException("Select an employee and an organization level.");
		}

		employeeRepository.findById(employeeId)
				.orElseThrow(() -> new IllegalArgumentException("The selected employee could not be found."));

		if (role == OrganizationRole.CEO) {
			if (reportsToEmployeeId != null) {
				throw new IllegalArgumentException("The CEO must be at the top and cannot report to another employee.");
			}
			assignmentRepository.findByRole(OrganizationRole.CEO).stream()
					.filter(existing -> !existing.getEmployeeId().equals(employeeId))
					.findAny()
					.ifPresent(existing -> {
						throw new IllegalArgumentException("Only one CEO can be assigned to the organization chart.");
					});
		} else {
			if (reportsToEmployeeId == null || reportsToEmployeeId.equals(employeeId)) {
				throw new IllegalArgumentException("Select a different employee at the required level as the manager.");
			}
			OrganizationAssignment parent = assignmentRepository.findByEmployeeId(reportsToEmployeeId)
					.orElseThrow(() -> new IllegalArgumentException(
							"Assign the reporting employee to the organization chart first."));
			if (parent.getRole() != role.getParentRole()) {
				throw new IllegalArgumentException("A " + role.getLabel() + " must report to a "
						+ role.getParentRole().getLabel() + ".");
			}
		}

		assignmentRepository.findByReportsToEmployeeId(employeeId).stream()
				.filter(child -> child.getRole().getParentRole() != role)
				.findAny()
				.ifPresent(child -> {
					throw new IllegalArgumentException(
							"Reassign this employee's direct reports before changing their organization level.");
				});

		OrganizationAssignment assignment = assignmentRepository.findByEmployeeId(employeeId)
				.orElseGet(OrganizationAssignment::new);
		assignment.setEmployeeId(employeeId);
		assignment.setRole(role);
		assignment.setReportsToEmployeeId(reportsToEmployeeId);
		assignmentRepository.save(assignment);
	}

	@Override
	@Transactional
	public void deleteAssignment(Long employeeId) {
		OrganizationAssignment assignment = assignmentRepository.findByEmployeeId(employeeId)
				.orElseThrow(() -> new IllegalArgumentException("This employee has no organization chart assignment."));
		if (!assignmentRepository.findByReportsToEmployeeId(employeeId).isEmpty()) {
			throw new IllegalArgumentException("Reassign this employee's direct reports before removing the assignment.");
		}
		assignmentRepository.delete(assignment);
	}

	private OrgChartDTO buildTree(OrganizationAssignment assignment, Map<Long, Employee> employeesById,
			Map<Long, List<OrganizationAssignment>> childrenByParent, Set<Long> visited) {
		if (!visited.add(assignment.getEmployeeId())) {
			return null;
		}
		Employee employee = employeesById.get(assignment.getEmployeeId());
		if (employee == null) {
			return null;
		}
		List<OrgChartDTO> children = childrenByParent.getOrDefault(assignment.getEmployeeId(), List.of()).stream()
				.map(child -> buildTree(child, employeesById, childrenByParent, visited))
				.filter(java.util.Objects::nonNull)
				.toList();
		return OrgChartDTO.builder()
				.employeeId(employee.getId())
				.employeeCode(employee.getEmployeeCode())
				.employeeName(employee.getEmployeeName())
				.designation(employee.getPositionJobTitle())
				.department(employee.getDepartment())
				.initials(initials(employee.getEmployeeName()))
				.managerId(assignment.getReportsToEmployeeId())
				.directReportCount((long) children.size())
				.organizationalLevel(assignment.getRole().getLabel())
				.organizationalLevelKey(assignment.getRole().name())
				.children(children)
				.build();
	}

	private Comparator<Employee> employeeOrder() {
		return Comparator.comparing((Employee employee) -> value(employee.getDepartment()),
				String.CASE_INSENSITIVE_ORDER)
				.thenComparing(employee -> value(employee.getEmployeeName()), String.CASE_INSENSITIVE_ORDER);
	}

	private String employeeName(Employee employee) {
		return employee == null ? "" : value(employee.getEmployeeName());
	}

	private String value(String value) {
		return value == null ? "" : value.trim();
	}

	private String initials(String name) {
		if (name == null || name.isBlank()) {
			return "";
		}
		return java.util.Arrays.stream(name.trim().split("\\s+"))
				.limit(2)
				.map(word -> String.valueOf(Character.toUpperCase(word.charAt(0))))
				.collect(Collectors.joining());
	}
}
