package com.pms.system.organization.service;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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

	public List<Employee> findDirectReports(Long authorityId, List<Employee> employees) {
		if (authorityId == null) {
			return List.of();
		}
		Map<Long, Employee> employeesById = indexById(employees);
		return employees.stream()
				.filter(employee -> employee.getId() != null && !employee.getId().equals(authorityId))
				.filter(employee -> {
					Resolution resolution = resolveGoalSheetManager(employee, employeesById);
					return resolution.manager() != null && authorityId.equals(resolution.manager().getId());
				})
				.toList();
	}

	/**
	 * Employees whose resolved manager (per {@link #resolveManager}) is the given employee. A cheap
	 * pre-filter keeps this from running the full resolution for every employee in the master.
	 */
	public List<Employee> findReportsOf(Employee manager, Map<Long, Employee> employeesById) {
		if (manager == null || manager.getId() == null) {
			return List.of();
		}
		String designationCode = normalize(manager.getDesignationCode());
		String employeeCode = normalize(manager.getEmployeeCode());
		Set<String> titleTokens = tokens(withoutOfficerSuffix(normalizePosition(manager.getPositionJobTitle())));
		return employeesById.values().stream()
				.filter(candidate -> !Objects.equals(candidate.getId(), manager.getId()))
				.filter(candidate -> {
					String code = normalize(candidate.getReportToPositionCode());
					if (!code.isEmpty() && (code.equals(designationCode) || code.equals(employeeCode))) {
						return true;
					}
					Set<String> reportTokens = tokens(
							withoutOfficerSuffix(normalizePosition(candidate.getReportToPosition())));
					if (reportTokens.stream().anyMatch(titleTokens::contains)) {
						return true;
					}
					return Objects.equals(candidate.getManagerId(), manager.getId());
				})
				.filter(candidate -> {
					Employee resolved = resolveManager(candidate, employeesById).manager();
					return resolved != null && Objects.equals(resolved.getId(), manager.getId());
				})
				.toList();
	}

	public Resolution resolveManager(Employee employee, Map<Long, Employee> employeesById) {
		String reportingPositionCode = normalize(employee.getReportToPositionCode());
		String reportingPosition = normalizePosition(employee.getReportToPosition());
		if (reportingPositionCode.isEmpty() && reportingPosition.isEmpty()) {
			Employee manager = employee.getManagerId() == null ? null : employeesById.get(employee.getManagerId());
			if (manager != null && !Objects.equals(manager.getId(), employee.getId())) {
				return new Resolution(manager, null);
			}
			return new Resolution(null, "No reporting authority is recorded for this employee.");
		}

		List<Employee> codeMatches = findCodeMatches(employee, employeesById, reportingPositionCode);
		List<Employee> titleMatches = findPositionMatches(employee, employeesById, employee.getReportToPosition());
		if (!codeMatches.isEmpty()) {
			List<Employee> matchingCodeAndTitle = intersectById(codeMatches, titleMatches);
			if (!titleMatches.isEmpty() && matchingCodeAndTitle.isEmpty()) {
				return new Resolution(null, "The reporting position code and title identify different employees.");
			}
			return chooseCandidate(employee, titleMatches.isEmpty() ? codeMatches : matchingCodeAndTitle);
		}
		if (!titleMatches.isEmpty()) {
			return chooseCandidate(employee, titleMatches);
		}
		return noMatchingEmployee(employee);
	}

	public Resolution resolveGoalSheetManager(Employee employee, Map<Long, Employee> employeesById) {
		String reportingPositionCode = normalize(employee.getReportToPositionCode());
		String reportingPosition = normalizePosition(employee.getReportToPosition());

		if (reportingPositionCode.isEmpty() && reportingPosition.isEmpty()) {
			Employee manager = employee.getManagerId() == null ? null : employeesById.get(employee.getManagerId());
			if (manager == null || Objects.equals(manager.getId(), employee.getId())) {
				return new Resolution(null, "No reporting authority is recorded for this employee.");
			}
			return chooseGoalSheetCandidate(employee, List.of(manager));
		}

		List<Employee> codeMatches = findCodeMatches(employee, employeesById, reportingPositionCode);
		List<Employee> titleMatches = findPositionMatches(employee, employeesById, employee.getReportToPosition());

		if (!codeMatches.isEmpty()) {
			List<Employee> matchingCodeAndTitle = intersectById(codeMatches, titleMatches);
			if (!titleMatches.isEmpty() && matchingCodeAndTitle.isEmpty()) {
				return new Resolution(null,
						"The reporting position code and title identify different employees.");
			}
			return chooseGoalSheetCandidate(employee, titleMatches.isEmpty() ? codeMatches : matchingCodeAndTitle);
		}
		if (!titleMatches.isEmpty()) {
			return chooseGoalSheetCandidate(employee, titleMatches);
		}
		return noMatchingEmployee(employee);
	}

	private Resolution noMatchingEmployee(Employee employee) {
		return new Resolution(null, "No employee in the master matches this reporting position "
				+ "(report_to_position_code='" + employee.getReportToPositionCode()
				+ "', report_to_position='" + employee.getReportToPosition() + "').");
	}

	private List<Employee> findCodeMatches(Employee reportee, Map<Long, Employee> employeesById,
			String reportingPositionCode) {
		if (reportingPositionCode.isEmpty()) {
			return List.of();
		}
		return employeesById.values().stream()
				.filter(candidate -> !Objects.equals(candidate.getId(), reportee.getId()))
				.filter(candidate -> reportingPositionCode.equals(normalize(candidate.getDesignationCode()))
						|| reportingPositionCode.equals(normalize(candidate.getEmployeeCode())))
				.toList();
	}

	private List<Employee> findPositionMatches(Employee reportee, Map<Long, Employee> employeesById,
			String reportingPosition) {
		String normalizedPosition = normalizePosition(reportingPosition);
		if (normalizedPosition.isEmpty()) {
			return List.of();
		}
		List<Employee> candidates = employeesById.values().stream()
				.filter(candidate -> !Objects.equals(candidate.getId(), reportee.getId()))
				.toList();
		List<Employee> exactMatches = candidates.stream()
				.filter(candidate -> normalizedPosition.equals(normalizePosition(candidate.getPositionJobTitle())))
				.toList();
		if (!exactMatches.isEmpty()) {
			return exactMatches;
		}

		String positionWithoutOfficer = withoutOfficerSuffix(normalizedPosition);
		List<Employee> suffixMatches = candidates.stream()
				.filter(candidate -> positionWithoutOfficer.equals(
						withoutOfficerSuffix(normalizePosition(candidate.getPositionJobTitle()))))
				.toList();
		if (!suffixMatches.isEmpty()) {
			return suffixMatches;
		}

		Set<String> positionTokens = tokens(positionWithoutOfficer);
		if (positionTokens.size() < 2) {
			return List.of();
		}
		return candidates.stream()
				.filter(candidate -> {
					Set<String> candidateTokens = tokens(
							withoutOfficerSuffix(normalizePosition(candidate.getPositionJobTitle())));
					return candidateTokens.size() >= 2
							&& (positionTokens.containsAll(candidateTokens)
									|| candidateTokens.containsAll(positionTokens));
				})
				.toList();
	}

	private List<Employee> intersectById(List<Employee> first, List<Employee> second) {
		Set<Long> secondIds = second.stream().map(Employee::getId).collect(Collectors.toSet());
		return first.stream().filter(candidate -> secondIds.contains(candidate.getId())).toList();
	}

	private Resolution chooseGoalSheetCandidate(Employee reportee, List<Employee> candidates) {
		List<Employee> inBranch = filterByBranch(reportee, candidates);
		if (inBranch.isEmpty()) {
			String departmentCode = normalize(reportee.getDepartmentCode());
			if (!departmentCode.isEmpty()) {
				List<Employee> sameDepartment = filter(candidates,
						candidate -> departmentCode.equals(normalize(candidate.getDepartmentCode())));
				if (sameDepartment.size() == 1) {
					return new Resolution(sameDepartment.get(0), null);
				}
			}
			// Branch context disambiguates repeated positions; a unique authority can be above branch level.
			if (candidates.size() == 1) {
				return new Resolution(candidates.get(0), null);
			}
			return new Resolution(null, "No reporting authority matching this position is recorded for the employee's branch.");
		}

		String departmentCode = normalize(reportee.getDepartmentCode());
		if (!departmentCode.isEmpty()) {
			List<Employee> sameDepartment = filter(inBranch,
					candidate -> departmentCode.equals(normalize(candidate.getDepartmentCode())));
			if (!sameDepartment.isEmpty()) {
				inBranch = sameDepartment;
			}
		}
		if (inBranch.size() == 1) {
			return new Resolution(inBranch.get(0), null);
		}
		return new Resolution(null,
				"Multiple employees match this reporting position in the employee's branch.");
	}

	private List<Employee> filterByBranch(Employee reportee, List<Employee> candidates) {
		String reporteeBranchCode = normalize(reportee.getBranchCode());
		String reporteeBranch = normalize(reportee.getBranch());
		if (!reporteeBranchCode.isEmpty()) {
			List<Employee> sameBranchCode = filter(candidates,
					candidate -> reporteeBranchCode.equals(normalize(candidate.getBranchCode())));
			if (!sameBranchCode.isEmpty()) {
				return sameBranchCode;
			}
			return filter(candidates, candidate -> normalize(candidate.getBranchCode()).isEmpty()
					&& (normalize(candidate.getBranch()).isEmpty()
							|| reporteeBranch.equals(normalize(candidate.getBranch()))));
		}
		if (!reporteeBranch.isEmpty()) {
			List<Employee> sameBranch = filter(candidates,
					candidate -> reporteeBranch.equals(normalize(candidate.getBranch())));
			if (!sameBranch.isEmpty()) {
				return sameBranch;
			}
			return filter(candidates, candidate -> normalize(candidate.getBranchCode()).isEmpty()
					&& normalize(candidate.getBranch()).isEmpty());
		}
		return candidates;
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

	private String normalizePosition(String value) {
		if (value == null) {
			return "";
		}
		String lowerCaseValue = value.toLowerCase(Locale.ROOT);
		StringBuilder normalized = new StringBuilder(lowerCaseValue.length());
		boolean pendingSeparator = false;
		int offset = 0;
		while (offset < lowerCaseValue.length()) {
			int codePoint = lowerCaseValue.codePointAt(offset);
			offset += Character.charCount(codePoint);
			int type = Character.getType(codePoint);
			boolean letterOrNumber = Character.isLetter(codePoint)
					|| type == Character.DECIMAL_DIGIT_NUMBER
					|| type == Character.LETTER_NUMBER
					|| type == Character.OTHER_NUMBER;
			if (letterOrNumber) {
				if (pendingSeparator) {
					normalized.append(' ');
					pendingSeparator = false;
				}
				normalized.appendCodePoint(codePoint);
			} else if (!normalized.isEmpty()) {
				pendingSeparator = true;
			}
		}
		return normalized.toString();
	}

	private String withoutOfficerSuffix(String position) {
		return position.replaceFirst("\\s+officer$", "");
	}

	private Set<String> tokens(String position) {
		if (position.isBlank()) {
			return Set.of();
		}
		return java.util.Arrays.stream(position.split("\\s+")).collect(Collectors.toSet());
	}

	public record Resolution(Employee manager, String message) {
	}
}
