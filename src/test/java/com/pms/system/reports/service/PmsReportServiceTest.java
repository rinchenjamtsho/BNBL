package com.pms.system.reports.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.dashboard.service.DashboardService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.feedback.service.Feedback360ReportService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.repository.BscPerspectiveRepository;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;

class PmsReportServiceTest {

	@Test
	void goalAchievementReportUsesVisibleEmployeesAndExistingProgressCalculation() {
		DashboardService dashboardService = mock(DashboardService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		GoalSheetRepository goalSheetRepository = mock(GoalSheetRepository.class);
		GoalRepository goalRepository = mock(GoalRepository.class);
		PerformanceCycleRepository cycleRepository = mock(PerformanceCycleRepository.class);
		PerformancePlanRepository planRepository = mock(PerformancePlanRepository.class);
		PerformanceReviewRepository reviewRepository = mock(PerformanceReviewRepository.class);
		BscPerspectiveRepository perspectiveRepository = mock(BscPerspectiveRepository.class);
		Feedback360ReportService feedbackService = mock(Feedback360ReportService.class);
		PmsReportService service = new PmsReportService(dashboardService, employeeRepository, goalSheetRepository,
				goalRepository, cycleRepository, planRepository, reviewRepository, perspectiveRepository,
				feedbackService);

		Employee employee = new Employee();
		employee.setId(7L);
		employee.setEmployeeCode("EMP007");
		employee.setEmployeeName("Example Employee");
		employee.setDepartmentCode("FIN");
		employee.setDepartment("Finance");
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(2026L);
		cycle.setCycleName("Annual");
		cycle.setPerformanceYear(2026);
		GoalSheet sheet = new GoalSheet();
		sheet.setId(11L);
		sheet.setEmployeeId(employee.getId());
		sheet.setPerformanceCycleId(cycle.getId());
		Goal goal = new Goal();
		goal.setId(12L);
		goal.setGoalCode("G-12");
		goal.setGoalTitle("Improve service");
		goal.setGoalSheetId(sheet.getId());
		goal.setProgressPercentage(42.5);

		when(dashboardService.getVisibleEmployeeIds("reporter")).thenReturn(Set.of(employee.getId()));
		when(employeeRepository.findAllById(Set.of(employee.getId()))).thenReturn(List.of(employee));
		when(cycleRepository.findAllByOrderByPerformanceYearDescStartDateDesc()).thenReturn(List.of(cycle));
		when(goalSheetRepository.findAll()).thenReturn(List.of(sheet));
		when(goalRepository.findByGoalSheetIdIn(Set.of(sheet.getId()))).thenReturn(List.of(goal));
		when(planRepository.findByEmployeeIdInAndPerformanceCycleIdIn(Set.of(employee.getId()),
				Set.of(cycle.getId()))).thenReturn(List.of());

		PmsReportService.ReportData report = service.generate("goal-achievement",
				PmsReportService.ReportFilters.empty(), "reporter");

		assertEquals("Goal Achievement Report", report.title());
		assertEquals(1, report.rows().size());
		assertEquals("42.5%", report.rows().get(0).get(8));
	}

	@Test
	void rejectsEmployeeFilterOutsideTheCurrentUsersScope() {
		DashboardService dashboardService = mock(DashboardService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		PmsReportService service = new PmsReportService(dashboardService, employeeRepository,
				mock(GoalSheetRepository.class), mock(GoalRepository.class), mock(PerformanceCycleRepository.class),
				mock(PerformancePlanRepository.class), mock(PerformanceReviewRepository.class),
				mock(BscPerspectiveRepository.class), mock(Feedback360ReportService.class));
		when(dashboardService.getVisibleEmployeeIds("reporter")).thenReturn(Set.of(7L));
		PmsReportService.ReportFilters filters = new PmsReportService.ReportFilters( null, null, null,
				99L, null, null, null, null, null, null, null, null, null);

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> service.generate("employee-performance", filters, "reporter"));

		assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
		verifyNoInteractions(employeeRepository);
	}
}
