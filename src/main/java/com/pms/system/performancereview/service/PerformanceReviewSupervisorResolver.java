package com.pms.system.performancereview.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.pms.system.employee.repository.EmployeeLifecycleHistoryRepository;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeLifecycleHistory;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class PerformanceReviewSupervisorResolver {

	private final PerformancePlanRepository performancePlanRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final EmployeeLifecycleHistoryRepository lifecycleHistoryRepository;

	public Long resolveTransferSupervisor(PerformanceReview review, Employee employee) {
		if (review.getPerformancePlanId() == null) {
			return null;
		}
		PerformancePlan plan = performancePlanRepository.findById(review.getPerformancePlanId())
				.orElseThrow(() -> new IllegalStateException("Performance plan not found for this review."));
		if (plan.getPerformanceCycleId() == null) {
			return null;
		}
		PerformanceCycle cycle = performanceCycleRepository.findById(plan.getPerformanceCycleId())
				.orElseThrow(() -> new IllegalStateException("Performance cycle not found for this review."));
		if (!Integer.valueOf(2026).equals(cycle.getPerformanceYear())) {
			return null;
		}
		if (cycle.getStartDate() == null || cycle.getEndDate() == null) {
			throw new IllegalStateException("Performance cycle dates are required for transfer appraisal routing.");
		}

		List<EmployeeLifecycleHistory> history = lifecycleHistoryRepository
				.findByEmployeeIdOrderBySourceChangedAtDescIdDesc(employee.getId());
		for (EmployeeLifecycleHistory event : history) {
			if (!isDepartmentTransfer(event)) {
				continue;
			}
			LocalDate transferDate = event.getSourceChangedAt().toLocalDate();
			if (transferDate.isBefore(cycle.getStartDate()) || transferDate.isAfter(cycle.getEndDate())) {
				continue;
			}
			LocalDate departmentStart = departmentStartDate(history, event, cycle.getStartDate(),
					employee.getDateOfJoining());
			if (!transferDate.isAfter(departmentStart.plusMonths(6))) {
				return null;
			}
			if (event.getPreviousManagerId() == null) {
				throw new IllegalStateException(
						"Previous supervisor is missing for a transfer that requires previous-supervisor appraisal routing.");
			}
			return event.getPreviousManagerId();
		}
		return null;
	}

	private LocalDate departmentStartDate(List<EmployeeLifecycleHistory> history, EmployeeLifecycleHistory transfer,
			LocalDate cycleStart, LocalDate dateOfJoining) {
		LocalDate departmentStart = dateOfJoining != null && dateOfJoining.isAfter(cycleStart)
				? dateOfJoining : cycleStart;
		String previousDepartment = transfer.getPreviousDepartment();
		if (previousDepartment == null || previousDepartment.isBlank()) {
			return departmentStart;
		}
		LocalDate lastDepartmentChange = history.stream()
				.filter(event -> event.getSourceChangedAt().isBefore(transfer.getSourceChangedAt()))
				.filter(PerformanceReviewSupervisorResolver::isDepartmentChange)
				.filter(event -> sameDepartment(event.getNewDepartment(), previousDepartment))
				.map(event -> event.getSourceChangedAt().toLocalDate())
				.max(LocalDate::compareTo)
				.orElse(null);
		return lastDepartmentChange != null && lastDepartmentChange.isAfter(departmentStart)
				? lastDepartmentChange : departmentStart;
	}

	private boolean isDepartmentTransfer(EmployeeLifecycleHistory event) {
		return event != null && "TRANSFER".equalsIgnoreCase(event.getEventType())
				&& isDepartmentChange(event);
	}

	private static boolean isDepartmentChange(EmployeeLifecycleHistory event) {
		return event != null && event.getSourceChangedAt() != null
				&& event.getPreviousDepartment() != null && !event.getPreviousDepartment().isBlank()
				&& event.getNewDepartment() != null && !event.getNewDepartment().isBlank()
				&& !sameDepartment(event.getPreviousDepartment(), event.getNewDepartment());
	}

	private static boolean sameDepartment(String first, String second) {
		if (first == null || second == null) {
			return Objects.equals(first, second);
		}
		return first.trim().equalsIgnoreCase(second.trim());
	}
}
