package com.pms.system.organization.service;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.pms.system.pms.entity.Employee;

@Component
public class ReportingHierarchyResolver {

	public Map<Long, Employee> indexById(List<Employee> employees) {
		return employees.stream()
				.filter(employee -> employee.getId() != null)
				.collect(Collectors.toMap(Employee::getId, employee -> employee, (first, duplicate) -> first));
	}

	public Map<Long, Employee> resolveManagers(List<Employee> employees) {
		Map<Long, Employee> employeesById = indexById(employees);
		Map<Long, Employee> managersByEmployee = new HashMap<>();
		for (Employee employee : employees) {
			if (employee.getId() == null) {
				continue;
			}
			Resolution resolution = resolveManager(employee, employeesById);
			if (resolution.manager() != null) {
				managersByEmployee.put(employee.getId(), resolution.manager());
			}
		}
		return managersByEmployee;
	}

	public Resolution resolveManager(Employee employee, Map<Long, Employee> employeesById) {
		if (employee.getManagerId() != null) {
			Employee manager = employeesById.get(employee.getManagerId());
			if (manager != null) {
				return new Resolution(manager, null);
			}
		}

		String reportingPositionCode = normalize(employee.getReportToPositionCode());
		String reportingPosition = normalize(employee.getReportToPosition());
		if (!reportingPositionCode.isEmpty()) {
			List<Employee> codeMatches = employeesById.values().stream()
					.filter(candidate -> !Objects.equals(candidate.getId(), employee.getId()))
					.filter(candidate -> reportingPositionCode.equals(normalize(candidate.getDesignationCode())))
					.toList();
			if (!codeMatches.isEmpty()) {
				Resolution codeResolution = chooseCandidate(employee, codeMatches);
				if (codeResolution.manager() != null || !reportingPosition.isEmpty()) {
					return codeResolution;
				}
			}
		}

		if (!reportingPosition.isEmpty()) {
			List<Employee> titleMatches = employeesById.values().stream()
					.filter(candidate -> !Objects.equals(candidate.getId(), employee.getId()))
					.filter(candidate -> reportingPosition.equals(normalize(candidate.getPositionJobTitle())))
					.toList();
			if (!titleMatches.isEmpty()) {
				return chooseCandidate(employee, titleMatches);
			}
		}

		if (employee.getManagerId() != null) {
			return new Resolution(null, "The recorded reporting employee could not be found in the employee master.");
		}
		if (reportingPosition.isEmpty() && reportingPositionCode.isEmpty()) {
			return new Resolution(null, "No reporting authority is recorded for this employee.");
		}
		return new Resolution(null, "No employee in the master matches this reporting position.");
	}

	private Resolution chooseCandidate(Employee reportee, List<Employee> candidates) {
		List<Employee> narrowed = narrowByDepartmentAndBranch(reportee, candidates);
		if (narrowed.size() == 1) {
			return new Resolution(narrowed.get(0), null);
		}
		return new Resolution(null,
				"Multiple employees match this reporting position; the reporting authority could not be determined.");
	}

	private List<Employee> narrowByDepartmentAndBranch(Employee reportee, List<Employee> candidates) {
		String departmentCode = normalize(reportee.getDepartmentCode());
		String branchCode = normalize(reportee.getBranchCode());
		List<Employee> narrowed = candidates;

		if (!departmentCode.isEmpty() && !branchCode.isEmpty()) {
			List<Employee> sameDepartmentAndBranch = filter(candidates,
					candidate -> departmentCode.equals(normalize(candidate.getDepartmentCode()))
							&& branchCode.equals(normalize(candidate.getBranchCode())));
			if (!sameDepartmentAndBranch.isEmpty()) {
				return sameDepartmentAndBranch;
			}
		}
		if (!departmentCode.isEmpty()) {
			narrowed = filter(candidates,
					candidate -> departmentCode.equals(normalize(candidate.getDepartmentCode())));
			if (!narrowed.isEmpty()) {
				return narrowed;
			}
		}
		if (!branchCode.isEmpty()) {
			narrowed = filter(candidates,
					candidate -> branchCode.equals(normalize(candidate.getBranchCode())));
			if (!narrowed.isEmpty()) {
				return narrowed;
			}
		}
		return candidates;
	}

	private List<Employee> filter(List<Employee> employees,
			java.util.function.Predicate<Employee> predicate) {
		return employees.stream().filter(predicate).toList();
	}

	private String normalize(String value) {
		return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
	}

	public record Resolution(Employee manager, String message) {
	}
}
