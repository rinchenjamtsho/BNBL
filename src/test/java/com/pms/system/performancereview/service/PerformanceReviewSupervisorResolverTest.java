package com.pms.system.performancereview.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.employee.repository.EmployeeLifecycleHistoryRepository;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeLifecycleHistory;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;

@ExtendWith(MockitoExtension.class)
class PerformanceReviewSupervisorResolverTest {

	private static final LocalDate CYCLE_START = LocalDate.of(2026, 1, 1);
	private static final LocalDate CYCLE_END = LocalDate.of(2026, 12, 31);

	@Mock
	private PerformancePlanRepository performancePlanRepository;
	@Mock
	private PerformanceCycleRepository performanceCycleRepository;
	@Mock
	private EmployeeLifecycleHistoryRepository lifecycleHistoryRepository;

	@InjectMocks
	private PerformanceReviewSupervisorResolver resolver;

	@Test
	void routesToPreviousSupervisorWhenDepartmentTenureExceedsSixMonths() {
		setupCycle(2026);
		EmployeeLifecycleHistory transfer = transfer("Finance", "Operations",
				LocalDate.of(2026, 7, 2), 8L);
		when(lifecycleHistoryRepository.findByEmployeeIdOrderBySourceChangedAtDescIdDesc(5L))
				.thenReturn(List.of(transfer));

		assertEquals(8L, resolver.resolveTransferSupervisor(review(), employee()));
	}

	@Test
	void doesNotUsePreviousSupervisorAtExactlySixMonths() {
		setupCycle(2026);
		EmployeeLifecycleHistory transfer = transfer("Finance", "Operations",
				LocalDate.of(2026, 7, 1), 8L);
		when(lifecycleHistoryRepository.findByEmployeeIdOrderBySourceChangedAtDescIdDesc(5L))
				.thenReturn(List.of(transfer));

		assertNull(resolver.resolveTransferSupervisor(review(), employee()));
	}

	@Test
	void measuresTenureFromTheLatestEntryIntoThePreviousDepartment() {
		setupCycle(2026);
		EmployeeLifecycleHistory transferIntoPreviousDepartment = transfer("Finance", "Operations",
				LocalDate.of(2026, 7, 2), 7L);
		EmployeeLifecycleHistory transferOut = transfer("Operations", "Risk",
				LocalDate.of(2026, 10, 2), 8L);
		when(lifecycleHistoryRepository.findByEmployeeIdOrderBySourceChangedAtDescIdDesc(5L))
				.thenReturn(List.of(transferOut, transferIntoPreviousDepartment));

		assertNull(resolver.resolveTransferSupervisor(review(), employee()));
	}

	@Test
	void leavesOtherPerformanceYearsOnTheCurrentSupervisorRule() {
		setupCycle(2025);

		assertNull(resolver.resolveTransferSupervisor(review(), employee()));
	}

	private void setupCycle(int year) {
		PerformancePlan plan = new PerformancePlan();
		plan.setId(10L);
		plan.setPerformanceCycleId(20L);
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(year);
		cycle.setStartDate(CYCLE_START);
		cycle.setEndDate(CYCLE_END);
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(plan));
		when(performanceCycleRepository.findById(20L)).thenReturn(Optional.of(cycle));
	}

	private PerformanceReview review() {
		PerformanceReview review = new PerformanceReview();
		review.setPerformancePlanId(10L);
		return review;
	}

	private Employee employee() {
		Employee employee = new Employee();
		employee.setId(5L);
		employee.setDateOfJoining(LocalDate.of(2020, 1, 1));
		return employee;
	}

	private EmployeeLifecycleHistory transfer(String previousDepartment, String newDepartment,
			LocalDate effectiveDate, Long previousManagerId) {
		EmployeeLifecycleHistory history = new EmployeeLifecycleHistory();
		history.setEventType("TRANSFER");
		history.setSourceChangedAt(effectiveDate.atStartOfDay());
		history.setPreviousDepartment(previousDepartment);
		history.setNewDepartment(newDepartment);
		history.setPreviousManagerId(previousManagerId);
		return history;
	}
}
