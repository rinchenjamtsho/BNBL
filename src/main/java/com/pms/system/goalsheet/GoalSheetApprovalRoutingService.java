package com.pms.system.goalsheet;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.organization.service.ReportingHierarchyResolver;
import com.pms.system.pms.entity.Employee;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GoalSheetApprovalRoutingService {

	private final EmployeeRepository employeeRepository;
	private final ReportingHierarchyResolver reportingHierarchyResolver;

	public List<Employee> getApprovalChain(Employee subject) {
		if (subject == null || subject.getId() == null) {
			throw new IllegalArgumentException("A valid employee is required to resolve the approval hierarchy.");
		}

		Map<Long, Employee> employeesById = reportingHierarchyResolver.indexById(employeeRepository.findAll());
		employeesById.putIfAbsent(subject.getId(), subject);
		List<Employee> chain = new ArrayList<>();
		Set<Long> visited = new HashSet<>();
		visited.add(subject.getId());
		Employee reportee = subject;

		while (true) {
			ReportingHierarchyResolver.Resolution resolution = reportingHierarchyResolver
					.resolveGoalSheetManager(reportee, employeesById);
			Employee authority = resolution.manager();
			if (authority == null) {
				if (chain.isEmpty() && GoalSheetApprovalPolicy.isChiefExecutive(subject)
						&& hasReportingTarget(subject)
						&& resolution.message() != null
						&& resolution.message().startsWith("No employee in the master matches")) {
					return List.of();
				}
				throw new IllegalStateException("Unable to resolve the Goal Sheet approval hierarchy: "
						+ resolution.message());
			}
			if (authority.getId() == null || !visited.add(authority.getId())) {
				throw new IllegalStateException("A circular reporting relationship prevents Goal Sheet approval routing.");
			}

			chain.add(authority);
			if (GoalSheetApprovalPolicy.isChiefExecutive(subject)
					|| GoalSheetApprovalPolicy.isChiefExecutive(authority)) {
				return List.copyOf(chain);
			}
			reportee = authority;
		}
	}

	public Employee getInitialAuthority(Employee subject) {
		List<Employee> chain = getApprovalChain(subject);
		return chain.isEmpty() ? null : chain.get(0);
	}

	public Employee getNextAuthority(Employee subject, Long currentAuthorityId) {
		List<Employee> chain = getApprovalChain(subject);
		if (chain.isEmpty() && GoalSheetApprovalPolicy.isChiefExecutive(subject)
				&& currentAuthorityId == null) {
			return null;
		}

		for (int index = 0; index < chain.size(); index++) {
			if (chain.get(index).getId().equals(currentAuthorityId)) {
				if (index + 1 < chain.size()) {
					return chain.get(index + 1);
				}
				if (GoalSheetApprovalPolicy.isChiefExecutive(subject)
						|| GoalSheetApprovalPolicy.isChiefExecutive(chain.get(index))) {
					return null;
				}
				throw new IllegalStateException("The reporting hierarchy does not reach the CEO.");
			}
		}
		throw new IllegalStateException("The assigned approver is no longer in the employee's reporting hierarchy.");
	}

	public List<Employee> getDirectReports(Long authorityId) {
		return reportingHierarchyResolver.findDirectReports(authorityId, employeeRepository.findAll());
	}

	private boolean hasReportingTarget(Employee employee) {
		return employee.getReportToPositionCode() != null && !employee.getReportToPositionCode().isBlank()
				|| employee.getReportToPosition() != null && !employee.getReportToPosition().isBlank();
	}
}
