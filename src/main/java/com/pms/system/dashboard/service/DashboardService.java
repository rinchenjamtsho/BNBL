package com.pms.system.dashboard.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.EmployeeIdentityResolver;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.analytics.service.AnalyticsMeasure;
import com.pms.system.analytics.service.AnalyticsMeasureConfigurationService;
import com.pms.system.analytics.service.AnalyticsMeasureConfigurationService.MeasureOption;
import com.pms.system.analytics.service.AnalyticsView;
import com.pms.system.organization.service.ReportingHierarchyResolver;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.dashboard.service.DashboardVisualizationService.VisualizationData;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DashboardService {

	private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Thimphu");
	private static final String OVERDUE_STATUS = "OVERDUE";

	private final EmployeeRepository employeeRepository;
	private final GoalSheetRepository goalSheetRepository;
	private final GoalRepository goalRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final AnalyticsMeasureConfigurationService analyticsMeasureConfigurationService;
	private final RatingScaleRepository ratingScaleRepository;
	private final UserRepository userRepository;
	private final ReportingHierarchyResolver reportingHierarchyResolver;
	private final DashboardAnalyticsService dashboardAnalyticsService;
	private final DashboardVisualizationService dashboardVisualizationService;

	@Transactional(readOnly = true)
	public DashboardData getDashboard(String username, Long cycleId) {
		return buildDashboard(username, new DashboardFilters(cycleId, null, null, null, null, null, null));
	}

	@Transactional(readOnly = true)
	public DashboardData getDashboardWithFilters(String username, DashboardFilters requestedFilters) {
		return buildDashboard(username, requestedFilters);
	}

	private DashboardData buildDashboard(String username, DashboardFilters requestedFilters) {
		FilterSelection selection = selectFilters(requestedFilters);
		DashboardFilters filters = selection.filters();
		List<MeasureOption> measureOptions = selection.measureOptions();
		DashboardViewer viewer = resolveDashboardViewer(username, filters);
		User user = viewer.user();
		Employee employee = viewer.employee();
		Scope scope = viewer.scope();

		List<Employee> scopeEmployees = scope.allEmployees
				? employeeRepository.findAll()
				: employeeRepository.findAllById(scope.employeeIds);
		Set<Long> scopeEmployeeIds = scopeEmployees.stream().map(Employee::getId).filter(Objects::nonNull)
				.collect(Collectors.toSet());
		List<GoalSheet> scopeSheets = java.util.stream.Stream.concat(
				goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc().stream(),
				goalSheetRepository.findByStatusOrderByCreatedAtDesc(ApplicationStatus.CANCELLED).stream())
				.collect(Collectors.toMap(GoalSheet::getId, Function.identity(), (first, second) -> first,
						java.util.LinkedHashMap::new))
				.values().stream()
				.filter(sheet -> scopeEmployeeIds.contains(sheet.getEmployeeId()))
				.toList();
		List<PerformanceCycle> allCycles = performanceCycleRepository.findAll();
		LocalDate asOfDate = LocalDate.now(BUSINESS_TIME_ZONE);
		Map<Long, PerformanceCycle> cyclesById = allCycles.stream()
				.collect(Collectors.toMap(PerformanceCycle::getId, Function.identity(), (first, second) -> first));
		List<DepartmentOption> departmentOptions = departmentOptions(scopeEmployees);
		List<CategoryOption> categoryOptions = categoryOptions(scopeEmployees);
		List<ManagerOption> managerOptions = managerOptions(scopeEmployees);
		Set<String> availableStatuses = new TreeSet<>(scopeSheets.stream()
				.map(GoalSheet::getStatus).filter(Objects::nonNull).map(Enum::name).toList());
		availableStatuses.add("CANCELLED");
		availableStatuses.add(OVERDUE_STATUS);
		List<String> statusOptions = List.copyOf(availableStatuses);
		validateFilters(filters, departmentOptions, categoryOptions, managerOptions, statusOptions);
		VisibleData visibleData = filterVisibleData(scopeEmployees, scopeSheets, allCycles, cyclesById,
				filters, asOfDate);
		Set<Long> visibleEmployeeIds = visibleData.employeeIds();
		List<Employee> visibleEmployees = visibleData.employees();
		List<GoalSheet> visibleSheets = visibleData.sheets();
		List<Goal> goals = visibleData.goals();
		Map<Long, List<Goal>> goalsBySheet = visibleData.goalsBySheet();
		Map<Long, Employee> employeesById = visibleData.employeesById();
		Map<Long, String> cycleNames = visibleData.cycleNames();

		SheetCounts sheetCounts = sheetCounts(visibleSheets);
		double completionRate = goals.isEmpty() ? 0.0 : goals.stream()
				.map(Goal::getProgressPercentage).filter(Objects::nonNull)
				.mapToDouble(Double::doubleValue).average().orElse(0.0);

		List<StatusCount> statuses = visibleSheets.stream()
				.collect(Collectors.groupingBy(sheet -> displaySheetStatus(sheet, asOfDate), Collectors.counting()))
				.entrySet().stream()
				.map(entry -> new StatusCount(entry.getKey(), entry.getValue()))
				.sorted(Comparator.comparing(StatusCount::status))
				.toList();

		List<SheetSummary> sheetSummaries = visibleSheets.stream()
				.map(sheet -> toSummary(sheet, employeesById.get(sheet.getEmployeeId()),
						cycleNames.get(sheet.getPerformanceCycleId()), goalsBySheet.getOrDefault(sheet.getId(), List.of()),
						asOfDate))
				.toList();
		List<CycleStatus> cycleStatuses = visibleSheets.stream()
				.filter(sheet -> sheet.getPerformanceCycleId() != null)
				.collect(Collectors.groupingBy(GoalSheet::getPerformanceCycleId, Collectors.counting()))
				.entrySet().stream()
				.filter(entry -> cyclesById.containsKey(entry.getKey()))
				.map(entry -> {
					PerformanceCycle cycle = cyclesById.get(entry.getKey());
					return new CycleStatus(cycle.getId(), cycle.getCycleName(), cycle.getPerformanceYear(),
							cycle.getStatus() == null ? "Unknown" : displayStatus(cycle.getStatus()), entry.getValue(),
							cycle.getStartDate(), cycle.getEndDate());
				})
				.sorted(Comparator.comparing(CycleStatus::year, Comparator.nullsLast(Comparator.reverseOrder()))
						.thenComparing(CycleStatus::name, String.CASE_INSENSITIVE_ORDER))
				.toList();
		List<CycleOption> cycles = allCycles.stream()
				.filter(cycle -> !Boolean.FALSE.equals(cycle.getActive())
						|| cycle.getStatus() == PerformanceCycleStatus.CANCELLED)
				.map(cycle -> new CycleOption(cycle.getId(), cycle.getCycleName(), cycle.getPerformanceYear()))
				.sorted(Comparator.comparing(CycleOption::year, Comparator.nullsLast(Comparator.reverseOrder()))
						.thenComparing(CycleOption::name, String.CASE_INSENSITIVE_ORDER))
				.toList();
		List<RatingScale> ratingScales = ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc();
		Map<Long, RatingScale> ratingScalesById = ratingScales.stream()
				.collect(Collectors.toMap(RatingScale::getId, Function.identity(), (first, second) -> first));
		List<RatingCount> ratingDistribution = ratingScales.stream()
				.map(scale -> new RatingCount(scale.getRatingValue(), scale.getRatingName(),
						goals.stream().filter(goal -> scale.getId().equals(goal.getRatingScaleId())).count()))
				.toList();
		List<CycleTrend> trends = buildCycleTrends(visibleSheets, goalsBySheet, cycleNames, cyclesById,
				ratingScalesById);
		DashboardAnalyticsService.AnalyticsInput analyticsInput = new DashboardAnalyticsService.AnalyticsInput(
				filters, visibleEmployeeIds, visibleSheets, allCycles, cyclesById, goals, measureOptions, asOfDate);
		DashboardAnalyticsService.DashboardAnalytics analytics = dashboardAnalyticsService.analyze(analyticsInput);
		List<FeedbackTrend> feedbackTrends = analytics.feedbackTrends();
		SelectedMeasure selectedMeasure = analytics.selectedMeasure();
		StageAnalysis stageAnalysis = analytics.stageAnalysis();
		VisualizationData visualization = dashboardVisualizationService.create(filters.view(), trends, statuses,
				selectedMeasure, cycleStatuses, sheetSummaries);
		boolean canConfigureMeasures = analyticsMeasureConfigurationService.canManage(user);

		long reportEmployeeCount = isRecordFilterApplied(filters)
				? visibleSheets.stream().map(GoalSheet::getEmployeeId).filter(Objects::nonNull).distinct().count()
				: visibleEmployees.size();
		long overdueSheets = visibleSheets.stream().filter(sheet -> isOverdue(sheet, asOfDate)).count();
		long cancelledSheets = visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.CANCELLED).count();
		Summary summary = new Summary(reportEmployeeCount, visibleSheets.size(), goals.size(),
				goals.stream().filter(goal -> goal.getRatingScaleId() != null
						&& ratingScalesById.containsKey(goal.getRatingScaleId())).count(),
				sheetCounts.completed(), sheetCounts.inProgress(), sheetCounts.awaitingAction(),
				overdueSheets, cancelledSheets,
				round(completionRate));
		String viewerName = employee == null ? user.getFirstname() : employee.getEmployeeName();
		String roleTitle = employee == null ? "Administrator" : employee.getPositionJobTitle();
		return new DashboardData(scope.type, scope.label, viewerName, roleTitle, asOfDate,
				summary, statuses, cycles, cycleStatuses, sheetSummaries, ratingDistribution, trends,
				filters.cycleId(), filters,
				departmentOptions, categoryOptions, managerOptions, statusOptions, selectedMeasure, stageAnalysis,
				visualization, feedbackTrends, measureOptions, canConfigureMeasures);
	}

	private FilterSelection selectFilters(DashboardFilters requestedFilters) {
		DashboardFilters normalizedFilters = requestedFilters == null
				? new DashboardFilters(null, null, null, null, null, null, null)
				: normalizeFilters(requestedFilters);
		List<MeasureOption> measureOptions = analyticsMeasureConfigurationService.activeOptions();
		String requestedMeasureKey = normalizedFilters.measure();
		String selectedMeasureKey;
		if (requestedMeasureKey == null) {
			selectedMeasureKey = measureOptions.stream()
					.filter(option -> AnalyticsMeasure.AVERAGE.name().equals(option.key()))
					.map(MeasureOption::key).findFirst()
					.orElseGet(() -> measureOptions.get(0).key());
		} else if (measureOptions.stream().noneMatch(option -> option.key().equals(requestedMeasureKey))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"The selected analytics measure is not currently enabled.");
		} else {
			selectedMeasureKey = requestedMeasureKey;
		}
		DashboardFilters filters = new DashboardFilters(normalizedFilters.cycleId(),
				normalizedFilters.departmentCode(), normalizedFilters.category(), normalizedFilters.status(),
				normalizedFilters.managerId(), normalizedFilters.fromDate(), normalizedFilters.toDate(),
				selectedMeasureKey, normalizedFilters.view());
		return new FilterSelection(filters, measureOptions);
	}

	private DashboardViewer resolveDashboardViewer(String username, DashboardFilters filters) {
		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		Employee employee = EmployeeIdentityResolver
				.resolve(employeeRepository, username, user.getEmailAddress()).orElse(null);
		boolean administrator = user.getUserRoles().stream()
				.map(userRole -> normalize(userRole.getRole().getRoleName()))
				.anyMatch(role -> role.equals("admin") || role.equals("hr admin")
						|| role.equals("hr administrator") || role.equals("approver"));
		Scope scope = resolveScope(administrator, user, employee);
		if (filters.fromDate() != null && filters.toDate() != null
				&& filters.fromDate().isAfter(filters.toDate())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The start date must not be after the end date.");
		}
		if (filters.cycleId() != null && performanceCycleRepository.findById(filters.cycleId()).isEmpty()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Performance cycle not found.");
		}
		return new DashboardViewer(user, employee, scope);
	}

	private SheetCounts sheetCounts(List<GoalSheet> sheets) {
		long completed = sheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.COMPLETED
						|| sheet.getStatus() == ApplicationStatus.FINALIZED)
				.count();
		long inProgress = sheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.IN_PROGRESS
						|| sheet.getStatus() == ApplicationStatus.ACCEPTED
						|| sheet.getStatus() == ApplicationStatus.COMPLETION_SUBMITTED)
				.count();
		long awaitingAction = sheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.DRAFT
						|| sheet.getStatus() == ApplicationStatus.SUBMITTED
						|| sheet.getStatus() == ApplicationStatus.PENDING
						|| sheet.getStatus() == ApplicationStatus.REVISION_REQUESTED
						|| sheet.getStatus() == ApplicationStatus.APPROVED
						|| sheet.getStatus() == ApplicationStatus.VERIFIED
						|| sheet.getStatus() == ApplicationStatus.REJECTED
						|| sheet.getStatus() == ApplicationStatus.SENT_BACK_TO_APPLICANT
						|| sheet.getStatus() == ApplicationStatus.SENT_BACK_TO_VERIFIER)
				.count();
		return new SheetCounts(completed, inProgress, awaitingAction);
	}

	private boolean isRecordFilterApplied(DashboardFilters filters) {
		return filters.cycleId() != null || filters.departmentCode() != null
				|| filters.category() != null || filters.status() != null || filters.managerId() != null
				|| filters.fromDate() != null || filters.toDate() != null;
	}

	private List<CycleTrend> buildCycleTrends(List<GoalSheet> visibleSheets,
			Map<Long, List<Goal>> goalsBySheet, Map<Long, String> cycleNames,
			Map<Long, PerformanceCycle> cyclesById, Map<Long, RatingScale> ratingScalesById) {
		return visibleSheets.stream()
				.collect(Collectors.groupingBy(GoalSheet::getPerformanceCycleId))
				.entrySet().stream()
				.map(entry -> {
					List<Goal> cycleGoals = entry.getValue().stream()
							.flatMap(sheet -> goalsBySheet.getOrDefault(sheet.getId(), List.of()).stream())
							.toList();
					double averageCompletion = cycleGoals.stream().map(Goal::getProgressPercentage)
							.filter(Objects::nonNull).mapToDouble(Double::doubleValue).average().orElse(0.0);
					double averageRating = cycleGoals.stream()
							.map(Goal::getRatingScaleId)
							.filter(Objects::nonNull)
							.map(ratingScalesById::get)
							.filter(Objects::nonNull)
							.map(RatingScale::getRatingValue)
							.filter(Objects::nonNull)
							.mapToDouble(Double::doubleValue).average().orElse(0.0);
					return new CycleTrend(entry.getKey(), cycleNames.getOrDefault(entry.getKey(), "Cycle"),
							round(averageCompletion), round(averageRating), entry.getValue().size());
				})
				.sorted(Comparator.comparing((CycleTrend trend) -> {
					PerformanceCycle cycle = cyclesById.get(trend.cycleId());
					return cycle == null ? null : cycle.getStartDate();
				}, Comparator.nullsLast(Comparator.naturalOrder()))
						.thenComparing(CycleTrend::cycleId))
				.toList();
	}

	private VisibleData filterVisibleData(List<Employee> scopeEmployees, List<GoalSheet> scopeSheets,
			List<PerformanceCycle> allCycles, Map<Long, PerformanceCycle> cyclesById,
			DashboardFilters filters, LocalDate asOfDate) {
		Set<Long> visibleEmployeeIds = scopeEmployees.stream()
				.filter(item -> filters.departmentCode() == null
						|| filters.departmentCode().equalsIgnoreCase(departmentValue(item)))
				.filter(item -> filters.category() == null
						|| filters.category().equalsIgnoreCase(trim(item.getEmploymentType())))
				.filter(item -> filters.managerId() == null || filters.managerId().equals(item.getManagerId()))
				.map(Employee::getId).collect(Collectors.toSet());
		List<Employee> visibleEmployees = scopeEmployees.stream()
				.filter(item -> visibleEmployeeIds.contains(item.getId()))
				.toList();
		List<GoalSheet> scopedSheets = scopeSheets.stream()
				.filter(sheet -> visibleEmployeeIds.contains(sheet.getEmployeeId()))
				.toList();
		List<GoalSheet> visibleSheets = scopedSheets.stream()
				.filter(sheet -> filters.cycleId() == null || filters.cycleId().equals(sheet.getPerformanceCycleId()))
				.filter(sheet -> matchesStatus(sheet, filters.status(), asOfDate))
				.filter(sheet -> overlapsDateFilter(sheet, cyclesById, filters))
				.toList();
		Set<Long> scopedSheetIds = scopedSheets.stream().map(GoalSheet::getId).collect(Collectors.toSet());
		List<Goal> scopedGoals = scopedSheetIds.isEmpty() ? List.of()
				: goalRepository.findByGoalSheetIdIn(scopedSheetIds).stream()
						.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
						.toList();
		Set<Long> visibleSheetIds = visibleSheets.stream().map(GoalSheet::getId).collect(Collectors.toSet());
		Set<Long> cancelledSheetIds = visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.CANCELLED)
				.map(GoalSheet::getId).collect(Collectors.toSet());
		List<Goal> goals = scopedGoals.stream()
				.filter(goal -> visibleSheetIds.contains(goal.getGoalSheetId()))
				.filter(goal -> !cancelledSheetIds.contains(goal.getGoalSheetId()))
				.toList();
		Map<Long, List<Goal>> goalsBySheet = goals.stream()
				.collect(Collectors.groupingBy(Goal::getGoalSheetId));
		Map<Long, Employee> employeesById = visibleEmployees.stream()
				.collect(Collectors.toMap(Employee::getId, Function.identity(), (first, second) -> first));
		Map<Long, String> cycleNames = allCycles.stream()
				.collect(Collectors.toMap(PerformanceCycle::getId, PerformanceCycle::getCycleName,
						(first, second) -> first));
		return new VisibleData(visibleEmployeeIds, visibleEmployees, visibleSheets, goals, goalsBySheet,
				employeesById, cycleNames);
	}

	@Transactional(readOnly = true)
	public Set<Long> getVisibleEmployeeIds(String username) {
		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		Employee employee = EmployeeIdentityResolver
				.resolve(employeeRepository, username, user.getEmailAddress()).orElse(null);
		boolean administrator = user.getUserRoles() != null && user.getUserRoles().stream()
				.map(userRole -> userRole.getRole() == null ? null : normalize(userRole.getRole().getRoleName()))
				.filter(Objects::nonNull)
				.anyMatch(role -> role.equals("admin") || role.equals("hr admin")
						|| role.equals("hr administrator") || role.equals("approver"));
		Scope scope = resolveScope(administrator, user, employee);
		if (!scope.allEmployees()) {
			return Set.copyOf(scope.employeeIds());
		}
		return employeeRepository.findAll().stream()
				.map(Employee::getId)
				.filter(Objects::nonNull)
				.collect(Collectors.toUnmodifiableSet());
	}

	private void validateFilters(DashboardFilters filters, List<DepartmentOption> departments,
			List<CategoryOption> categories, List<ManagerOption> managers, List<String> statuses) {
		if (filters.departmentCode() != null
				&& departments.stream().noneMatch(option -> option.value().equalsIgnoreCase(filters.departmentCode()))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Department filter is outside your analytics access scope.");
		}
		if (filters.category() != null
				&& categories.stream().noneMatch(option -> option.value().equalsIgnoreCase(filters.category()))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Employee category filter is outside your analytics access scope.");
		}
		if (filters.managerId() != null
				&& managers.stream().noneMatch(option -> option.id().equals(filters.managerId()))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Manager filter is outside your analytics access scope.");
		}
		if (filters.status() != null && statuses.stream().noneMatch(status -> status.equals(filters.status()))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Appraisal status filter is outside your analytics access scope.");
		}
	}

	private boolean overlapsDateFilter(GoalSheet sheet, Map<Long, PerformanceCycle> cyclesById,
			DashboardFilters filters) {
		if (filters.fromDate() == null && filters.toDate() == null) {
			return true;
		}
		PerformanceCycle cycle = cyclesById.get(sheet.getPerformanceCycleId());
		if (cycle == null || cycle.getStartDate() == null || cycle.getEndDate() == null) {
			return false;
		}
		return (filters.fromDate() == null || !cycle.getEndDate().isBefore(filters.fromDate()))
				&& (filters.toDate() == null || !cycle.getStartDate().isAfter(filters.toDate()));
	}

	static boolean overlapsDateFilter(PerformanceCycle cycle, DashboardFilters filters) {
		if (filters.fromDate() == null && filters.toDate() == null) {
			return true;
		}
		if (cycle.getStartDate() == null || cycle.getEndDate() == null) {
			return false;
		}
		return (filters.fromDate() == null || !cycle.getEndDate().isBefore(filters.fromDate()))
				&& (filters.toDate() == null || !cycle.getStartDate().isAfter(filters.toDate()));
	}

	private List<DepartmentOption> departmentOptions(List<Employee> employees) {
		Map<String, String> options = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
		for (Employee employee : employees) {
			String value = departmentValue(employee);
			if (value != null) {
				options.putIfAbsent(value, trim(employee.getDepartment()) == null ? value : trim(employee.getDepartment()));
			}
		}
		return options.entrySet().stream().map(entry -> new DepartmentOption(entry.getKey(), entry.getValue())).toList();
	}

	private List<CategoryOption> categoryOptions(List<Employee> employees) {
		Map<String, String> options = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
		for (Employee employee : employees) {
			String category = trim(employee.getEmploymentType());
			if (category != null) {
				options.putIfAbsent(category, category);
			}
		}
		return options.entrySet().stream().map(entry -> new CategoryOption(entry.getKey(), entry.getValue())).toList();
	}

	private List<ManagerOption> managerOptions(List<Employee> employees) {
		Set<Long> managerIds = employees.stream().map(Employee::getManagerId).filter(Objects::nonNull)
				.collect(Collectors.toSet());
		return employees.stream().filter(employee -> managerIds.contains(employee.getId()))
				.filter(employee -> employee.getId() != null)
				.map(employee -> new ManagerOption(employee.getId(),
						trim(employee.getEmployeeName()) == null ? "Employee " + employee.getId()
								: employee.getEmployeeName()))
				.sorted(Comparator.comparing(ManagerOption::name, String.CASE_INSENSITIVE_ORDER))
				.toList();
	}

	private static DashboardFilters normalizeFilters(DashboardFilters filters) {
		String status = trim(filters.status());
		if (status != null) {
			if (status.equalsIgnoreCase(OVERDUE_STATUS)) {
				status = OVERDUE_STATUS;
			} else {
				try {
					status = ApplicationStatus.valueOf(status.toUpperCase(Locale.ROOT)).name();
				} catch (IllegalArgumentException e) {
					throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown appraisal status filter.");
				}
			}
		}
		String measure = trim(filters.measure());
		if (measure != null) {
			try {
				measure = AnalyticsMeasure.valueOf(measure.toUpperCase(Locale.ROOT)).name();
			} catch (IllegalArgumentException e) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown analytics measure.");
			}
		}
		String view = trim(filters.view());
		if (view != null) {
			try {
				view = AnalyticsView.valueOf(view.toUpperCase(Locale.ROOT)).name();
			} catch (IllegalArgumentException e) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown analytics view.");
			}
		}
		return new DashboardFilters(filters.cycleId(), trim(filters.departmentCode()), trim(filters.category()),
				status, filters.managerId(), filters.fromDate(), filters.toDate(), measure, view);
	}

	private static String departmentValue(Employee employee) {
		String code = trim(employee.getDepartmentCode());
		return code == null ? trim(employee.getDepartment()) : code;
	}

	private static String trim(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private Scope resolveScope(boolean administrator, User user, Employee employee) {
		if (administrator || isChiefHr(user, employee)) {
			return new Scope(true, Set.of(), "organization", "Organization");
		}
		if (employee == null) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Your account is not linked to an employee profile.");
		}
		String designation = normalize(employee.getDesignationCode() + " " + employee.getPositionJobTitle());
		if (designation.contains("ceo") || designation.contains("chief executive")) {
			return new Scope(true, Set.of(), "organization", "Organization");
		}
		boolean branchManager = hasRole(user, "BRANCH_MANAGER") || designation.contains("branch manager");
		boolean reportingLeader = hasRole(user, "DIRECTOR", "VERTICAL_DIRECTOR", "CHIEF")
				|| designation.contains("director") || designation.contains("chief");
		if (branchManager || reportingLeader) {
			Set<Long> reportIds = findAllReports(employee.getId(), employeeRepository.findAll());
			reportIds.add(employee.getId());
			return new Scope(false, reportIds, "team", "My hierarchy");
		}
		if (designation.contains("department head") || designation.contains("head of department")
				|| designation.contains("head")) {
			Set<Long> departmentIds = employee.getDepartmentCode() == null ? new HashSet<>()
					: employeeRepository.findByDepartmentCodeIgnoreCase(employee.getDepartmentCode()).stream()
							.map(Employee::getId).collect(Collectors.toSet());
			departmentIds.add(employee.getId());
			return new Scope(false, departmentIds, "department", "Department");
		}
		return new Scope(false, Set.of(employee.getId()), "individual", "My performance");
	}

	private boolean isChiefHr(User user, Employee employee) {
		String designation = employee == null ? ""
				: normalize(employee.getDesignationCode() + " " + employee.getPositionJobTitle());
		return hasRole(user, "CHIEF_HR")
				|| designation.contains("chief hr")
				|| designation.contains("chief human resource")
				|| designation.contains("human resource chief");
	}

	private boolean hasRole(User user, String... expectedRoles) {
		if (user == null || user.getUserRoles() == null) {
			return false;
		}
		Set<String> normalizedExpectedRoles = java.util.Arrays.stream(expectedRoles)
				.map(DashboardService::normalize)
				.collect(Collectors.toSet());
		return user.getUserRoles().stream()
				.map(userRole -> userRole.getRole() == null ? null : userRole.getRole().getRoleName())
				.filter(Objects::nonNull)
				.map(DashboardService::normalize)
				.anyMatch(normalizedExpectedRoles::contains);
	}

	private Set<Long> findAllReports(Long managerId, List<Employee> employees) {
		Set<Long> reportIds = new HashSet<>();
		Map<Long, List<Long>> reportsByManager = new java.util.HashMap<>();
		reportingHierarchyResolver.resolveManagers(employees).forEach((reportId, manager) -> {
			if (manager.getId() != null) {
				reportsByManager.computeIfAbsent(manager.getId(), ignored -> new ArrayList<>()).add(reportId);
			}
		});
		ArrayDeque<Long> pendingManagers = new ArrayDeque<>();
		pendingManagers.add(managerId);
		while (!pendingManagers.isEmpty()) {
			Long currentManagerId = pendingManagers.removeFirst();
			for (Long reportId : reportsByManager.getOrDefault(currentManagerId, List.of())) {
				if (!reportId.equals(managerId) && reportIds.add(reportId)) {
					pendingManagers.addLast(reportId);
				}
			}
		}
		reportIds.remove(managerId);
		return reportIds;
	}

	private SheetSummary toSummary(GoalSheet sheet, Employee employee, String cycleName, List<Goal> goals,
			LocalDate asOfDate) {
		double completion = goals.stream().map(Goal::getProgressPercentage).filter(Objects::nonNull)
				.mapToDouble(Double::doubleValue).average().orElse(0.0);
		long completedGoals = goals.stream().filter(goal -> goal.getProgressPercentage() != null
				&& goal.getProgressPercentage() >= 100.0).count();
		return new SheetSummary(sheet.getId(), sheet.getSheetCode(), sheet.getSheetTitle(),
				employee == null ? "Employee" : employee.getEmployeeName(),
				employee == null ? "" : employee.getPositionJobTitle(),
				employee == null ? "" : employee.getDepartment(),
				cycleName == null ? "—" : cycleName, displaySheetStatus(sheet, asOfDate),
				goals.size(), completedGoals, round(completion),
				sheet.getUpdatedAt() == null ? "" : sheet.getUpdatedAt().toString(),
				sheet.getPerformanceCycleId(), effectiveDeadline(sheet));
	}

	private static LocalDate effectiveDeadline(GoalSheet sheet) {
		LocalDateTime deadline = sheet.getExtendedDeadline() == null
				? sheet.getFinalDeadline() : sheet.getExtendedDeadline();
		return deadline == null ? null : deadline.toLocalDate();
	}

	private static String displayStatus(ApplicationStatus status) {
		String normalized = status.name().toLowerCase(Locale.ROOT).replace('_', ' ');
		return Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
	}

	private static String displayStatus(PerformanceCycleStatus status) {
		String normalized = status.name().toLowerCase(Locale.ROOT).replace('_', ' ');
		return Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
	}

	private static String displaySheetStatus(GoalSheet sheet, LocalDate asOfDate) {
		if (isOverdue(sheet, asOfDate)) {
			return "Overdue";
		}
		return sheet.getStatus() == null ? "Unknown" : displayStatus(sheet.getStatus());
	}

	private static boolean matchesStatus(GoalSheet sheet, String status, LocalDate asOfDate) {
		if (status == null) {
			return true;
		}
		if (OVERDUE_STATUS.equals(status)) {
			return isOverdue(sheet, asOfDate);
		}
		return sheet.getStatus() != null && status.equals(sheet.getStatus().name());
	}

	private static boolean isOverdue(GoalSheet sheet, LocalDate asOfDate) {
		if (Boolean.FALSE.equals(sheet.getActive()) || sheet.getStatus() == null
				|| sheet.getStatus() == ApplicationStatus.COMPLETED
				|| sheet.getStatus() == ApplicationStatus.FINALIZED
				|| sheet.getStatus() == ApplicationStatus.CANCELLED) {
			return false;
		}
		LocalDateTime deadline = sheet.getExtendedDeadline() == null
				? sheet.getFinalDeadline() : sheet.getExtendedDeadline();
		return deadline != null && deadline.toLocalDate().isBefore(asOfDate);
	}

	private static String normalize(String value) {
		if (value == null) {
			return "";
		}
		String normalized = value.toLowerCase(Locale.ROOT).trim();
		if (normalized.startsWith("role_")) {
			normalized = normalized.substring("role_".length());
		}
		return normalized.replace('_', ' ');
	}

	private static double round(double value) {
		return Math.round(value * 10.0) / 10.0;
	}

	private record Scope(boolean allEmployees, Set<Long> employeeIds, String type, String label) {
	}

	private record FilterSelection(DashboardFilters filters, List<MeasureOption> measureOptions) {
	}

	private record DashboardViewer(User user, Employee employee, Scope scope) {
	}

	private record VisibleData(Set<Long> employeeIds, List<Employee> employees, List<GoalSheet> sheets,
			List<Goal> goals, Map<Long, List<Goal>> goalsBySheet, Map<Long, Employee> employeesById,
			Map<Long, String> cycleNames) {
	}

	private record SheetCounts(long completed, long inProgress, long awaitingAction) {
	}

	public record DashboardData(String scope, String scopeLabel, String viewerName, String roleTitle,
			LocalDate asOfDate, Summary summary, List<StatusCount> statuses, List<CycleOption> cycles,
			List<CycleStatus> cycleStatuses, List<SheetSummary> goalSheets, List<RatingCount> ratingDistribution,
			List<CycleTrend> trends,
			Long selectedCycleId, DashboardFilters filters, List<DepartmentOption> departments,
			List<CategoryOption> categories, List<ManagerOption> managers, List<String> statusesAvailable,
			SelectedMeasure selectedMeasure, StageAnalysis stageAnalysis, VisualizationData visualization,
			List<FeedbackTrend> feedbackTrends, List<MeasureOption> measureOptions,
			boolean canConfigureMeasures) {
		public DashboardData(String scope, String scopeLabel, String viewerName, String roleTitle,
				LocalDate asOfDate, Summary summary, List<StatusCount> statuses, List<CycleOption> cycles,
				List<CycleStatus> cycleStatuses, List<SheetSummary> goalSheets,
				List<RatingCount> ratingDistribution, List<CycleTrend> trends, Long selectedCycleId,
				DashboardFilters filters, List<DepartmentOption> departments, List<CategoryOption> categories,
				List<ManagerOption> managers, List<String> statusesAvailable, SelectedMeasure selectedMeasure,
				StageAnalysis stageAnalysis, VisualizationData visualization,
				List<FeedbackTrend> feedbackTrends) {
			this(scope, scopeLabel, viewerName, roleTitle, asOfDate, summary, statuses, cycles, cycleStatuses,
					goalSheets, ratingDistribution, trends, selectedCycleId, filters, departments, categories,
					managers, statusesAvailable, selectedMeasure, stageAnalysis, visualization,
					feedbackTrends, List.of(), false);
		}

		public DashboardData(String scope, String scopeLabel, String viewerName, String roleTitle,
				LocalDate asOfDate, Summary summary, List<StatusCount> statuses, List<CycleOption> cycles,
				List<CycleStatus> cycleStatuses, List<SheetSummary> goalSheets,
				List<RatingCount> ratingDistribution, List<CycleTrend> trends, Long selectedCycleId,
				DashboardFilters filters, List<DepartmentOption> departments, List<CategoryOption> categories,
				List<ManagerOption> managers, List<String> statusesAvailable, SelectedMeasure selectedMeasure,
				StageAnalysis stageAnalysis, VisualizationData visualization) {
			this(scope, scopeLabel, viewerName, roleTitle, asOfDate, summary, statuses, cycles, cycleStatuses,
					goalSheets, ratingDistribution, trends, selectedCycleId, filters, departments, categories,
					managers, statusesAvailable, selectedMeasure, stageAnalysis, visualization, List.of(), List.of(),
					false);
		}

		public DashboardData(String scope, String scopeLabel, String viewerName, String roleTitle,
				LocalDate asOfDate, Summary summary, List<StatusCount> statuses, List<CycleOption> cycles,
				List<CycleStatus> cycleStatuses, List<SheetSummary> goalSheets,
				List<RatingCount> ratingDistribution, List<CycleTrend> trends, Long selectedCycleId,
				DashboardFilters filters, List<DepartmentOption> departments, List<CategoryOption> categories,
				List<ManagerOption> managers, List<String> statusesAvailable, SelectedMeasure selectedMeasure,
				StageAnalysis stageAnalysis) {
			this(scope, scopeLabel, viewerName, roleTitle, asOfDate, summary, statuses, cycles, cycleStatuses,
					goalSheets, ratingDistribution, trends, selectedCycleId, filters, departments, categories,
					managers, statusesAvailable, selectedMeasure, stageAnalysis, VisualizationData.empty());
		}

		public DashboardData(String scope, String scopeLabel, String viewerName, String roleTitle,
				LocalDate asOfDate, Summary summary, List<StatusCount> statuses, List<CycleOption> cycles,
				List<CycleStatus> cycleStatuses, List<SheetSummary> goalSheets,
				List<RatingCount> ratingDistribution, List<CycleTrend> trends, Long selectedCycleId,
				DashboardFilters filters, List<DepartmentOption> departments, List<CategoryOption> categories,
				List<ManagerOption> managers, List<String> statusesAvailable, SelectedMeasure selectedMeasure) {
			this(scope, scopeLabel, viewerName, roleTitle, asOfDate, summary, statuses, cycles, cycleStatuses,
					goalSheets, ratingDistribution, trends, selectedCycleId, filters, departments, categories,
					managers, statusesAvailable, selectedMeasure, StageAnalysis.empty());
		}

		public DashboardData(String scope, String scopeLabel, String viewerName, String roleTitle,
				LocalDate asOfDate, Summary summary, List<StatusCount> statuses, List<CycleOption> cycles,
				List<CycleStatus> cycleStatuses, List<SheetSummary> goalSheets,
				List<RatingCount> ratingDistribution, List<CycleTrend> trends, Long selectedCycleId,
				DashboardFilters filters, List<DepartmentOption> departments, List<CategoryOption> categories,
				List<ManagerOption> managers, List<String> statusesAvailable) {
			this(scope, scopeLabel, viewerName, roleTitle, asOfDate, summary, statuses, cycles, cycleStatuses,
					goalSheets, ratingDistribution, trends, selectedCycleId, filters, departments, categories,
					managers, statusesAvailable, new SelectedMeasure("AVERAGE",
							"Average released appraisal rating", "0", 0, List.of()), StageAnalysis.empty(),
					VisualizationData.empty(), List.of(), List.of(), false);
		}
	}

	public record DashboardFilters(Long cycleId, String departmentCode, String category, String status,
			Long managerId, LocalDate fromDate, LocalDate toDate, String measure, String view) {
		public DashboardFilters(Long cycleId, String departmentCode, String category, String status,
				Long managerId, LocalDate fromDate, LocalDate toDate, String measure) {
			this(cycleId, departmentCode, category, status, managerId, fromDate, toDate, measure, null);
		}

		public DashboardFilters(Long cycleId, String departmentCode, String category, String status,
				Long managerId, LocalDate fromDate, LocalDate toDate) {
			this(cycleId, departmentCode, category, status, managerId, fromDate, toDate, null, null);
		}
	}

	public record SelectedMeasure(String key, String label, String value, long recordCount,
			List<RatingCount> distribution) {
	}

	public record StageAnalysis(String bottleneckStage, double bottleneckAverageDays,
			List<StageDuration> durations) {
		private static StageAnalysis empty() {
			return new StageAnalysis("", 0.0, List.of());
		}
	}

	public record StageDuration(String stageName, double averageDays, long sampleCount) {
	}

	public record FeedbackTrend(String month, long feedbackCount, long acknowledgedCount,
			double acknowledgementRate, long recipientCount, long engagedRecipientCount,
			Double averageRating, long ratedFeedbackCount) {
	}

	public record Summary(long employeeCount, long goalSheetCount, long goalCount, long ratedGoalCount,
			long completedSheets, long inProgressSheets, long awaitingActionSheets, long overdueSheets,
			long cancelledSheets, double completionRate) {
	}

	public record StatusCount(String status, long count) {
	}

	public record CycleOption(Long id, String name, Integer year) {
	}

	public record CycleStatus(Long id, String name, Integer year, String status, long goalSheetCount,
			LocalDate startDate, LocalDate endDate) {
		public CycleStatus(Long id, String name, Integer year, String status, long goalSheetCount) {
			this(id, name, year, status, goalSheetCount, null, null);
		}
	}

	public record RatingCount(Double ratingValue, String ratingName, long count) {
	}

	public record CycleTrend(Long cycleId, String cycleName, double averageCompletion,
			double averageRating, long goalSheetCount) {
	}

	public record DepartmentOption(String value, String label) {
	}

	public record CategoryOption(String value, String label) {
	}

	public record ManagerOption(Long id, String name) {
	}

	public record SheetSummary(Long id, String sheetCode, String title, String employeeName,
			String designation, String department, String cycleName, String status, int goalCount,
			long completedGoals, double completionRate, String updatedAt, Long performanceCycleId,
			LocalDate deadline) {
		public SheetSummary(Long id, String sheetCode, String title, String employeeName,
				String designation, String department, String cycleName, String status, int goalCount,
				long completedGoals, double completionRate, String updatedAt) {
			this(id, sheetCode, title, employeeName, designation, department, cycleName, status,
					goalCount, completedGoals, completionRate, updatedAt, null, null);
		}
	}
}
