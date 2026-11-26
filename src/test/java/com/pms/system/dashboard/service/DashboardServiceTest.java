package com.pms.system.dashboard.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.organization.service.ReportingHierarchyResolver;
import com.pms.system.analytics.service.AnalyticsMeasure;
import com.pms.system.analytics.service.AnalyticsMeasureConfigurationService;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Feedback;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private GoalSheetRepository goalSheetRepository;
	@Mock
	private GoalRepository goalRepository;
	@Mock
	private PerformanceCycleRepository performanceCycleRepository;
	@Mock
	private PerformancePlanRepository performancePlanRepository;
	@Mock
	private PerformanceReviewRepository performanceReviewRepository;
	@Mock
	private FeedbackRepository feedbackRepository;
	@Mock
	private AnalyticsMeasureConfigurationService analyticsMeasureConfigurationService;
	@Mock
	private RatingScaleRepository ratingScaleRepository;
	@Mock
	private UserRepository userRepository;
	@Spy
	private ReportingHierarchyResolver reportingHierarchyResolver = new ReportingHierarchyResolver();

	@InjectMocks
	private DashboardService dashboardService;

	@BeforeEach
	void configureDefaultAnalyticsMeasures() {
		org.mockito.Mockito.lenient().when(analyticsMeasureConfigurationService.activeOptions()).thenReturn(
				List.of(AnalyticsMeasure.COUNT, AnalyticsMeasure.SUM, AnalyticsMeasure.AVERAGE,
						AnalyticsMeasure.DISTRIBUTION).stream()
						.map(measure -> new AnalyticsMeasureConfigurationService.MeasureOption(
								measure.name(), measure.defaultLabel()))
						.toList());
		org.mockito.Mockito.lenient().when(analyticsMeasureConfigurationService.canManage(any(User.class)))
				.thenReturn(false);
	}

	@Test
	void adminRoleWithRolePrefixGetsOrganizationScope() {
		User user = userWithRole("ROLE_ADMIN");
		Employee firstEmployee = employee(1L, "Employee One", null);
		Employee secondEmployee = employee(2L, "Employee Two", null);
		prepareEmptyDashboard(user, List.of(firstEmployee, secondEmployee));

		DashboardService.DashboardData dashboard = dashboardService.getDashboard("admin", null);

		assertEquals("organization", dashboard.scope());
		assertEquals(2, dashboard.summary().employeeCount());
	}

	@Test
	void chiefHrRoleGetsOrganizationScope() {
		User chiefHr = userWithRole("CHIEF_HR");
		Employee hrChief = employee(1L, "HR Chief", "Chief HR");
		Employee director = employee(2L, "Director", "Director");
		Employee employee = employee(3L, "Employee", "Analyst");
		prepareEmptyDashboard(chiefHr, List.of(hrChief, director, employee));

		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(chiefHr));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com")).thenReturn(List.of(hrChief));
		DashboardService.DashboardData dashboard = dashboardService.getDashboard("admin", null);

		assertEquals("organization", dashboard.scope());
		assertEquals(3, dashboard.summary().employeeCount());
	}

	@Test
	void directorsAndOtherChiefsSeeOnlyTheirReportingHierarchy() {
		Employee director = employee(1L, "Director", "Director");
		director.setEmployeeCode("DIR01");
		Employee chief = employee(2L, "Chief", "Division Chief");
		chief.setEmployeeCode("CHIEF01");
		chief.setReportToPositionCode("DIR01");
		chief.setReportToPosition("Director");
		Employee branchManager = employee(3L, "Branch Manager", "Branch Manager");
		branchManager.setEmployeeCode("BM01");
		branchManager.setReportToPositionCode("CHIEF01");
		branchManager.setReportToPosition("Division Chief");
		Employee officer = employee(4L, "Officer", "Officer");
		officer.setEmployeeCode("OFF01");
		officer.setReportToPositionCode("BM01");
		officer.setReportToPosition("Branch Manager");
		Employee analyst = employee(5L, "Analyst", "Analyst");
		analyst.setEmployeeCode("AN01");
		analyst.setReportToPositionCode("OFF01");
		analyst.setReportToPosition("Officer");
		Employee outside = employee(6L, "Outside Employee", "Analyst");
		outside.setEmployeeCode("OUT01");
		List<Employee> employees = List.of(director, chief, branchManager, officer, analyst, outside);

		User directorUser = userWithRole("DIRECTOR");
		directorUser.setEmailAddress("director@example.com");
		User chiefUser = userWithRole("CHIEF");
		chiefUser.setEmailAddress("chief@example.com");
		User branchManagerUser = userWithRole("BRANCH_MANAGER");
		branchManagerUser.setEmailAddress("manager@example.com");

		prepareHierarchyViewer("director", directorUser, director, employees);
		prepareHierarchyViewer("chief", chiefUser, chief, employees);
		prepareHierarchyViewer("manager", branchManagerUser, branchManager, employees);
		stubEmployeeScope(employees);

		DashboardService.DashboardData directorDashboard = dashboardService.getDashboard("director", null);
		DashboardService.DashboardData chiefDashboard = dashboardService.getDashboard("chief", null);
		DashboardService.DashboardData managerDashboard = dashboardService.getDashboard("manager", null);

		assertEquals("team", directorDashboard.scope());
		assertEquals(5, directorDashboard.summary().employeeCount());
		assertEquals("team", chiefDashboard.scope());
		assertEquals(4, chiefDashboard.summary().employeeCount());
		assertEquals("team", managerDashboard.scope());
		assertEquals(3, managerDashboard.summary().employeeCount());
	}

	@Test
	void departmentHeadWithoutDepartmentStillGetsDepartmentScope() {
		User user = userWithRole("USER");
		Employee departmentHead = employee(7L, "Department Head", "Department Head");
		when(userRepository.findByUsername("viewer")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com"))
				.thenReturn(List.of(departmentHead));
		when(employeeRepository.findAllById(any())).thenReturn(List.of(departmentHead));
		prepareEmptyLists();

		DashboardService.DashboardData dashboard = dashboardService.getDashboard("viewer", null);

		assertEquals("department", dashboard.scope());
		assertEquals(1, dashboard.summary().employeeCount());
	}

	@Test
	void individualScopeLoadsOnlyTheViewersEmployeeId() {
		User user = userWithRole("USER");
		Employee employee = employee(9L, "Individual", null);
		when(userRepository.findByUsername("viewer")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com"))
				.thenReturn(List.of(employee));
		when(employeeRepository.findAllById(any())).thenReturn(List.of(employee));
		prepareEmptyLists();

		DashboardService.DashboardData dashboard = dashboardService.getDashboard("viewer", null);

		assertEquals("individual", dashboard.scope());
		verify(employeeRepository).findAllById(Set.of(9L));
	}

	@Test
	void dashboardFiltersApplyToTotalsDistributionAndTrends() {
		User admin = userWithRole("ADMIN");
		Employee manager = employee(1L, "Manager", "Manager");
		manager.setDepartmentCode("FIN");
		manager.setDepartment("Finance");
		Employee financeEmployee = employee(2L, "Finance Employee", "Analyst");
		financeEmployee.setDepartmentCode("FIN");
		financeEmployee.setDepartment("Finance");
		financeEmployee.setEmploymentType("Regular");
		financeEmployee.setManagerId(1L);
		Employee hrEmployee = employee(3L, "HR Employee", "Officer");
		hrEmployee.setDepartmentCode("HR");
		hrEmployee.setDepartment("Human Resources");
		hrEmployee.setEmploymentType("Contract");
		hrEmployee.setManagerId(1L);
		PerformanceCycle cycle = cycle(2026L, "Annual Cycle", LocalDate.parse("2026-01-01"),
				LocalDate.parse("2026-12-31"));
		GoalSheet financeSheet = sheet(10L, 2L, 2026L, ApplicationStatus.COMPLETED);
		GoalSheet hrSheet = sheet(11L, 3L, 2026L, ApplicationStatus.IN_PROGRESS);
		Goal financeGoal = goal(20L, 10L, 80.0);
		Goal hrGoal = goal(21L, 11L, 40.0);
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com")).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(List.of(manager, financeEmployee, hrEmployee));
		when(goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of(financeSheet, hrSheet));
		when(goalSheetRepository.findByStatusOrderByCreatedAtDesc(ApplicationStatus.CANCELLED)).thenReturn(List.of());
		when(goalRepository.findByGoalSheetIdIn(any())).thenReturn(List.of(financeGoal, hrGoal));
		when(performanceCycleRepository.findById(2026L)).thenReturn(Optional.of(cycle));
		when(performanceCycleRepository.findAll()).thenReturn(List.of(cycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of());

		DashboardService.DashboardData dashboard = dashboardService.getDashboardWithFilters("admin",
				new DashboardService.DashboardFilters(2026L, "FIN", "Regular", "completed", 1L,
						LocalDate.parse("2026-02-01"), LocalDate.parse("2026-11-30")));

		assertEquals(1, dashboard.summary().employeeCount());
		assertEquals(1, dashboard.summary().goalSheetCount());
		assertEquals(1, dashboard.summary().goalCount());
		assertEquals(80.0, dashboard.summary().completionRate());
		assertEquals(1, dashboard.trends().size());
		assertEquals(1, dashboard.goalSheets().size());
		assertEquals(2026L, dashboard.filters().cycleId());
	}

	@Test
	void analyticsMeasuresUseOnlyReleasedRatingsWithinTheSelectedScope() {
		User admin = userWithRole("ADMIN");
		Employee financeEmployee = employee(2L, "Finance Employee", "Analyst");
		financeEmployee.setDepartmentCode("FIN");
		financeEmployee.setDepartment("Finance");
		Employee hrEmployee = employee(3L, "HR Employee", "Officer");
		hrEmployee.setDepartmentCode("HR");
		hrEmployee.setDepartment("Human Resources");
		PerformanceCycle cycle = cycle(2026L, "Annual Cycle", LocalDate.parse("2026-01-01"),
				LocalDate.parse("2026-12-31"));
		GoalSheet stageSheet = sheet(15L, 2L, 2026L, ApplicationStatus.COMPLETED);
		stageSheet.setCreatedAt(LocalDateTime.parse("2026-01-01T10:00:00"));
		stageSheet.setSubmittedAt(LocalDateTime.parse("2026-01-03T10:00:00"));
		stageSheet.setApprovedAt(LocalDateTime.parse("2026-01-05T10:00:00"));
		PerformancePlan financePlan = new PerformancePlan();
		financePlan.setId(50L);
		financePlan.setEmployeeId(2L);
		financePlan.setPerformanceCycleId(2026L);
		PerformancePlan hrPlan = new PerformancePlan();
		hrPlan.setId(51L);
		hrPlan.setEmployeeId(3L);
		hrPlan.setPerformanceCycleId(2026L);
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com")).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(List.of(financeEmployee, hrEmployee));
		when(goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of(stageSheet));
		when(goalSheetRepository.findByStatusOrderByCreatedAtDesc(ApplicationStatus.CANCELLED)).thenReturn(List.of());
		when(goalRepository.findByGoalSheetIdIn(any())).thenReturn(List.of());
		when(performanceCycleRepository.findById(2026L)).thenReturn(Optional.of(cycle));
		when(performanceCycleRepository.findAll()).thenReturn(List.of(cycle));
		when(performancePlanRepository.findByEmployeeIdInAndPerformanceCycleIdIn(Set.of(2L), Set.of(2026L)))
				.thenReturn(List.of(financePlan));
		when(performanceReviewRepository.findByPerformancePlanIdInAndFinalRatingReleasedAtIsNotNull(List.of(50L)))
				.thenReturn(List.of(releasedReview(50L, "3.5"), releasedReview(50L, "4.0"),
						releasedReview(50L, "7.0")));
		when(performanceReviewRepository.findByPerformancePlanIdIn(List.of(50L)))
				.thenReturn(List.of(releasedReview(50L, "3.5"), releasedReview(50L, "4.0"),
						releasedReview(50L, "7.0")));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of());

		DashboardService.DashboardData count = dashboardService.getDashboardWithFilters("admin",
				analyticsFilters("COUNT"));
		DashboardService.DashboardData sum = dashboardService.getDashboardWithFilters("admin",
				analyticsFilters("SUM"));
		DashboardService.DashboardData average = dashboardService.getDashboardWithFilters("admin",
				analyticsFilters("AVERAGE"));
		DashboardService.DashboardData distribution = dashboardService.getDashboardWithFilters("admin",
				analyticsFilters("DISTRIBUTION"));

		assertEquals("2", count.selectedMeasure().value());
		assertEquals("7.5", sum.selectedMeasure().value());
		assertEquals("3.75", average.selectedMeasure().value());
		assertEquals("Supervisor sign-off", average.stageAnalysis().bottleneckStage());
		assertEquals(3.0, average.stageAnalysis().bottleneckAverageDays());
		assertEquals(2.0, average.stageAnalysis().durations().stream()
				.filter(stage -> stage.stageName().equals("Goal sheet preparation"))
				.findFirst().orElseThrow().averageDays());
		assertEquals(2.0, average.stageAnalysis().durations().stream()
				.filter(stage -> stage.stageName().equals("Goal sheet approval"))
				.findFirst().orElseThrow().averageDays());
		assertEquals(2, distribution.selectedMeasure().recordCount());
		assertEquals(List.of("3.5", "4"), distribution.selectedMeasure().distribution().stream()
				.map(DashboardService.RatingCount::ratingName).toList());
		assertEquals("Released appraisal ratings", distribution.visualization().pieTitle());
		org.mockito.Mockito.verify(performancePlanRepository, org.mockito.Mockito.times(4))
				.findByEmployeeIdInAndPerformanceCycleIdIn(Set.of(2L), Set.of(2026L));
		org.mockito.Mockito.verify(performanceReviewRepository, org.mockito.Mockito.times(4))
				.findByPerformancePlanIdInAndFinalRatingReleasedAtIsNotNull(List.of(50L));
		org.mockito.Mockito.verify(performanceReviewRepository, org.mockito.Mockito.times(4))
				.findByPerformancePlanIdIn(List.of(50L));
	}

	@Test
	void dashboardExposesHrEnabledMeasureWithItsConfiguredLabel() {
		User admin = userWithRole("HR_ADMIN");
		Employee employee = employee(2L, "Finance Employee", "Analyst");
		PerformanceCycle cycle = cycle(2026L, "Annual Cycle", LocalDate.parse("2026-01-01"),
				LocalDate.parse("2026-12-31"));
		GoalSheet sheet = sheet(10L, 2L, 2026L, ApplicationStatus.COMPLETED);
		Goal goal = goal(20L, 10L, 80.0);
		List<AnalyticsMeasureConfigurationService.MeasureOption> options =
				List.of(AnalyticsMeasure.COUNT, AnalyticsMeasure.SUM, AnalyticsMeasure.AVERAGE,
						AnalyticsMeasure.DISTRIBUTION).stream()
						.map(measure -> new AnalyticsMeasureConfigurationService.MeasureOption(
								measure.name(), measure.defaultLabel()))
						.collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
		options.add(new AnalyticsMeasureConfigurationService.MeasureOption("GOAL_COUNT", "Goals monitored"));
		when(analyticsMeasureConfigurationService.activeOptions()).thenReturn(options);
		when(analyticsMeasureConfigurationService.canManage(admin)).thenReturn(true);
		when(userRepository.findByUsername("hr")).thenReturn(Optional.of(admin));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com")).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(List.of(employee));
		when(goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of(sheet));
		when(goalSheetRepository.findByStatusOrderByCreatedAtDesc(ApplicationStatus.CANCELLED)).thenReturn(List.of());
		when(goalRepository.findByGoalSheetIdIn(any())).thenReturn(List.of(goal));
		when(performanceCycleRepository.findById(2026L)).thenReturn(Optional.of(cycle));
		when(performanceCycleRepository.findAll()).thenReturn(List.of(cycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of());

		DashboardService.DashboardData dashboard = dashboardService.getDashboardWithFilters("hr",
				new DashboardService.DashboardFilters(2026L, null, null, null, null,
						null, null, "GOAL_COUNT"));

		assertEquals("GOAL_COUNT", dashboard.selectedMeasure().key());
		assertEquals("Goals monitored", dashboard.selectedMeasure().label());
		assertEquals("1 goals", dashboard.selectedMeasure().value());
		assertEquals(1, dashboard.selectedMeasure().recordCount());
		assertTrue(dashboard.canConfigureMeasures());
		assertTrue(dashboard.measureOptions().stream().anyMatch(option -> option.key().equals("GOAL_COUNT")));
	}

	@Test
	void dashboardBuildsChartDataFromFilteredGoalSheets() {
		User admin = userWithRole("ADMIN");
		Employee financeEmployee = employee(2L, "Finance Employee", "Analyst");
		financeEmployee.setDepartmentCode("FIN");
		financeEmployee.setDepartment("Finance");
		financeEmployee.setEmploymentType("Regular");
		PerformanceCycle cycle = cycle(2026L, "Annual Cycle", LocalDate.parse("2026-01-01"),
				LocalDate.parse("2026-12-31"));
		GoalSheet sheet = sheet(10L, 2L, 2026L, ApplicationStatus.COMPLETED);
		sheet.setSheetTitle("Quarterly goals");
		sheet.setFinalDeadline(LocalDate.parse("2026-03-15").atStartOfDay());
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com")).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(List.of(financeEmployee));
		when(goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of(sheet));
		when(goalSheetRepository.findByStatusOrderByCreatedAtDesc(ApplicationStatus.CANCELLED)).thenReturn(List.of());
		when(goalRepository.findByGoalSheetIdIn(any())).thenReturn(List.of());
		when(performanceCycleRepository.findById(2026L)).thenReturn(Optional.of(cycle));
		when(performanceCycleRepository.findAll()).thenReturn(List.of(cycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of());

		DashboardService.DashboardData dashboard = dashboardService.getDashboardWithFilters("admin",
				new DashboardService.DashboardFilters(2026L, "FIN", "Regular", null, null,
						null, null, null, "LINE"));

		assertEquals("LINE", dashboard.visualization().view());
		assertEquals(1, dashboard.visualization().bars().size());
		assertEquals(1, dashboard.visualization().bars().get(0).goalSheetCount());
		assertEquals(100.0, dashboard.visualization().bars().get(0).widthPercent());
		assertEquals("40,190", dashboard.visualization().linePoints());
		assertEquals(1, dashboard.visualization().pieSlices().size());
		assertEquals("Completed", dashboard.visualization().pieSlices().get(0).label());
		assertEquals(1, dashboard.visualization().pieSlices().get(0).count());
		assertEquals(1, dashboard.visualization().ganttItems().size());
		assertEquals(0.0, dashboard.visualization().ganttItems().get(0).leftPercent());
		assertEquals(100.0, dashboard.visualization().ganttItems().get(0).widthPercent());
		assertEquals("Finance", dashboard.visualization().pivotTable().rows().get(0).department());
		assertEquals(List.of(1L), dashboard.visualization().pivotTable().rows().get(0).cycleCounts());
		assertTrue(dashboard.visualization().calendarMonths().stream()
				.flatMap(month -> month.weeks().stream())
				.flatMap(week -> week.days().stream())
				.flatMap(day -> day.events().stream())
				.anyMatch(event -> event.date().equals(LocalDate.parse("2026-03-15"))
						&& event.label().contains("Quarterly goals")));
	}

	@Test
	void feedbackEngagementTrendsRespectScopeDatesAndExcludeAnonymousFeedback() {
		User admin = userWithRole("ADMIN");
		Employee financeEmployee = employee(2L, "Finance Employee", "Analyst");
		financeEmployee.setDepartmentCode("FIN");
		financeEmployee.setDepartment("Finance");
		Employee hrEmployee = employee(3L, "HR Employee", "Officer");
		hrEmployee.setDepartmentCode("HR");
		hrEmployee.setDepartment("Human Resources");
		PerformanceCycle cycle = cycle(2026L, "Annual Cycle", LocalDate.parse("2026-01-01"),
				LocalDate.parse("2026-12-31"));
		GoalSheet financeSheet = sheet(10L, 2L, 2026L, ApplicationStatus.COMPLETED);
		List<Feedback> feedback = List.of(
				feedback(2L, "PEER", LocalDateTime.parse("2026-05-10T09:00:00"), true, 4.0),
				feedback(2L, "SUPERVISOR", LocalDateTime.parse("2026-05-12T09:00:00"), false, 5.0),
				anonymousFeedback(2L, LocalDateTime.parse("2026-05-13T09:00:00")),
				feedback(3L, "PEER", LocalDateTime.parse("2026-05-14T09:00:00"), true, 3.0),
				feedback(2L, "PEER", LocalDateTime.parse("2026-06-02T09:00:00"), true, 2.0));
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com")).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(List.of(financeEmployee, hrEmployee));
		when(goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of(financeSheet));
		when(goalSheetRepository.findByStatusOrderByCreatedAtDesc(ApplicationStatus.CANCELLED)).thenReturn(List.of());
		when(goalRepository.findByGoalSheetIdIn(any())).thenReturn(List.of());
		when(performanceCycleRepository.findById(2026L)).thenReturn(Optional.of(cycle));
		when(performanceCycleRepository.findAll()).thenReturn(List.of(cycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of());
		when(feedbackRepository.findByEmployeeIdInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
				List.of(2L), LocalDate.parse("2026-05-01").atStartOfDay(),
				LocalDate.parse("2026-06-01").atStartOfDay())).thenReturn(feedback);

		DashboardService.DashboardData dashboard = dashboardService.getDashboardWithFilters("admin",
				new DashboardService.DashboardFilters(2026L, "FIN", null, "COMPLETED", null,
						LocalDate.parse("2026-05-01"), LocalDate.parse("2026-05-31")));

		assertEquals(1, dashboard.feedbackTrends().size());
		DashboardService.FeedbackTrend may = dashboard.feedbackTrends().get(0);
		assertEquals("May 2026", may.month());
		assertEquals(2, may.feedbackCount());
		assertEquals(1, may.acknowledgedCount());
		assertEquals(50.0, may.acknowledgementRate());
		assertEquals(1, may.recipientCount());
		assertEquals(1, may.engagedRecipientCount());
		assertEquals(4.5, may.averageRating());
		assertEquals(2, may.ratedFeedbackCount());
		verify(feedbackRepository).findByEmployeeIdInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
				List.of(2L), LocalDate.parse("2026-05-01").atStartOfDay(),
				LocalDate.parse("2026-06-01").atStartOfDay());
	}

	@Test
	void analyticsFiltersCannotExpandAnIndividualUsersScope() {
		User viewer = userWithRole("USER");
		Employee employee = employee(9L, "Individual", "Analyst");
		employee.setDepartmentCode("FIN");
		employee.setDepartment("Finance");
		when(userRepository.findByUsername("viewer")).thenReturn(Optional.of(viewer));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com")).thenReturn(List.of(employee));
		when(employeeRepository.findAllById(any())).thenReturn(List.of(employee));
		when(goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of());
		when(goalSheetRepository.findByStatusOrderByCreatedAtDesc(ApplicationStatus.CANCELLED)).thenReturn(List.of());
		when(performanceCycleRepository.findAll()).thenReturn(List.of());

		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> dashboardService.getDashboardWithFilters("viewer",
						new DashboardService.DashboardFilters(null, "HR", null, null, null, null, null)));

		assertEquals(HttpStatus.FORBIDDEN, denied.getStatusCode());
	}

	@Test
	void dashboardReportsOverdueAndCancelledReviewsAndCycleStatuses() {
		User admin = userWithRole("ADMIN");
		Employee employee = employee(2L, "Employee", "Analyst");
		GoalSheet overdueSheet = sheet(10L, 2L, 2026L, ApplicationStatus.IN_PROGRESS);
		overdueSheet.setFinalDeadline(LocalDate.now(ZoneId.of("Asia/Thimphu")).minusDays(1).atStartOfDay());
		GoalSheet completedSheet = sheet(11L, 2L, 2026L, ApplicationStatus.COMPLETED);
		completedSheet.setFinalDeadline(LocalDate.now(ZoneId.of("Asia/Thimphu")).minusDays(1).atStartOfDay());
		GoalSheet extendedSheet = sheet(13L, 2L, 2026L, ApplicationStatus.IN_PROGRESS);
		extendedSheet.setFinalDeadline(LocalDate.now(ZoneId.of("Asia/Thimphu")).minusDays(1).atStartOfDay());
		extendedSheet.setExtendedDeadline(LocalDate.now(ZoneId.of("Asia/Thimphu")).plusDays(1).atStartOfDay());
		GoalSheet cancelledSheet = sheet(12L, 2L, 2026L, ApplicationStatus.CANCELLED);
		cancelledSheet.setActive(false);
		PerformanceCycle cancelledCycle = cycle(2026L, "Cancelled Cycle",
				LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"));
		cancelledCycle.setStatus(PerformanceCycleStatus.CANCELLED);
		cancelledCycle.setActive(false);
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com")).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(List.of(employee));
		when(goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc())
				.thenReturn(List.of(overdueSheet, completedSheet, extendedSheet));
		when(goalSheetRepository.findByStatusOrderByCreatedAtDesc(ApplicationStatus.CANCELLED))
				.thenReturn(List.of(cancelledSheet));
		when(goalRepository.findByGoalSheetIdIn(any())).thenReturn(List.of());
		when(performanceCycleRepository.findAll()).thenReturn(List.of(cancelledCycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of());

		DashboardService.DashboardData dashboard = dashboardService.getDashboard("admin", null);

		assertEquals(1, dashboard.summary().overdueSheets());
		assertEquals(1, dashboard.summary().cancelledSheets());
		assertEquals(1, dashboard.summary().completedSheets());
		assertEquals("Overdue", dashboard.goalSheets().stream()
				.filter(summary -> summary.id().equals(10L)).findFirst().orElseThrow().status());
		assertEquals("In progress", dashboard.goalSheets().stream()
				.filter(summary -> summary.id().equals(13L)).findFirst().orElseThrow().status());
		assertEquals(1, dashboard.statuses().stream().filter(status -> status.status().equals("Cancelled"))
				.findFirst().orElseThrow().count());
		assertEquals("Cancelled", dashboard.cycleStatuses().get(0).status());

		DashboardService.DashboardData overdueOnly = dashboardService.getDashboardWithFilters("admin",
				new DashboardService.DashboardFilters(null, null, null, "overdue", null, null, null));
		assertEquals(List.of(10L), overdueOnly.goalSheets().stream().map(DashboardService.SheetSummary::id).toList());
		DashboardService.DashboardData cancelledOnly = dashboardService.getDashboardWithFilters("admin",
				new DashboardService.DashboardFilters(null, null, null, "cancelled", null, null, null));
		assertEquals(List.of(12L), cancelledOnly.goalSheets().stream().map(DashboardService.SheetSummary::id).toList());
	}

	private void prepareEmptyDashboard(User user, List<Employee> employees) {
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("viewer@example.com")).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(employees);
		prepareEmptyLists();
	}

	private void prepareHierarchyViewer(String username, User user, Employee employee, List<Employee> employees) {
		when(userRepository.findByUsername(username)).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase(user.getEmailAddress())).thenReturn(List.of(employee));
		when(employeeRepository.findAll()).thenReturn(employees);
		prepareEmptyLists();
	}

	private void stubEmployeeScope(List<Employee> employees) {
		org.mockito.Mockito.doAnswer(invocation -> {
			Iterable<Long> requestedIds = invocation.getArgument(0);
			Set<Long> ids = new HashSet<>();
			requestedIds.forEach(ids::add);
			return employees.stream().filter(item -> ids.contains(item.getId())).toList();
		}).when(employeeRepository).findAllById(any());
	}

	private void prepareEmptyLists() {
		when(goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of());
		when(goalSheetRepository.findByStatusOrderByCreatedAtDesc(ApplicationStatus.CANCELLED)).thenReturn(List.of());
		when(performanceCycleRepository.findAll()).thenReturn(List.of());
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of());
	}

	private static User userWithRole(String roleName) {
		User user = new User();
		user.setEmailAddress("viewer@example.com");
		user.setFirstname("Viewer");
		Role role = new Role();
		role.setRoleName(roleName);
		user.addRole(role);
		return user;
	}

	private static Employee employee(Long id, String name, String positionJobTitle) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeName(name);
		employee.setPositionJobTitle(positionJobTitle);
		return employee;
	}

	private static GoalSheet sheet(Long id, Long employeeId, Long cycleId, ApplicationStatus status) {
		GoalSheet sheet = new GoalSheet();
		sheet.setId(id);
		sheet.setEmployeeId(employeeId);
		sheet.setPerformanceCycleId(cycleId);
		sheet.setStatus(status);
		sheet.setActive(true);
		return sheet;
	}

	private static Goal goal(Long id, Long sheetId, double completion) {
		Goal goal = new Goal();
		goal.setId(id);
		goal.setGoalSheetId(sheetId);
		goal.setProgressPercentage(completion);
		goal.setActive(true);
		return goal;
	}

	private static Feedback feedback(Long recipientId, String source, LocalDateTime createdAt,
			boolean acknowledged, Double rating) {
		Feedback feedback = new Feedback();
		feedback.setEmployeeId(recipientId);
		feedback.setFeedbackSource(source);
		feedback.setCreatedAt(createdAt);
		feedback.setAcknowledged(acknowledged);
		feedback.setRating(rating);
		return feedback;
	}

	private static Feedback anonymousFeedback(Long recipientId, LocalDateTime createdAt) {
		Feedback feedback = feedback(recipientId, "360", createdAt, false, null);
		feedback.setIsAnonymous(true);
		feedback.setReviewerId(99L);
		return feedback;
	}

	private static DashboardService.DashboardFilters analyticsFilters(String measure) {
		return new DashboardService.DashboardFilters(2026L, "FIN", null, null, null, null, null, measure);
	}

	private static PerformanceReview releasedReview(Long planId, String rating) {
		PerformanceReview review = new PerformanceReview();
		review.setPerformancePlanId(planId);
		review.setConvergedRating(new BigDecimal(rating));
		review.setCreatedAt(LocalDateTime.parse("2026-01-01T10:00:00"));
		review.setEmployeeSignedOffAt(LocalDateTime.parse("2026-01-02T10:00:00"));
		review.setSupervisorSignedOffAt(LocalDateTime.parse("2026-01-05T10:00:00"));
		review.setFinalRatingReleasedAt(LocalDateTime.parse("2026-01-05T22:00:00"));
		return review;
	}

	private static PerformanceCycle cycle(Long id, String name, LocalDate start, LocalDate end) {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(id);
		cycle.setCycleName(name);
		cycle.setPerformanceYear(2026);
		cycle.setStartDate(start);
		cycle.setEndDate(end);
		return cycle;
	}
}
