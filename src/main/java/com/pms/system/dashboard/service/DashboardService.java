package com.pms.system.dashboard.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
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
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.entity.Feedback;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardService {

	private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Thimphu");

	private final EmployeeRepository employeeRepository;
	private final GoalSheetRepository goalSheetRepository;
	private final GoalRepository goalRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final PerformancePlanRepository performancePlanRepository;
	private final PerformanceReviewRepository performanceReviewRepository;
	private final FeedbackRepository feedbackRepository;
	private final AnalyticsMeasureConfigurationService analyticsMeasureConfigurationService;
	private final RatingScaleRepository ratingScaleRepository;
	private final UserRepository userRepository;
	private final ReportingHierarchyResolver reportingHierarchyResolver;

	@Transactional(readOnly = true)
	public DashboardData getDashboard(String username, Long cycleId) {
		return getDashboardWithFilters(username, new DashboardFilters(cycleId, null, null, null, null, null, null));
	}

	@Transactional(readOnly = true)
	public DashboardData getDashboardWithFilters(String username, DashboardFilters requestedFilters) {
		DashboardFilters normalizedFilters = requestedFilters == null
				? new DashboardFilters(null, null, null, null, null, null, null)
				: normalizeFilters(requestedFilters);
		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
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
		availableStatuses.add("OVERDUE");
		List<String> statusOptions = List.copyOf(availableStatuses);
		validateFilters(filters, departmentOptions, categoryOptions, managerOptions, statusOptions);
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
				.collect(Collectors.toMap(PerformanceCycle::getId, PerformanceCycle::getCycleName, (first, second) -> first));

		long completedSheets = visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.COMPLETED
						|| sheet.getStatus() == ApplicationStatus.FINALIZED)
				.count();
		long inProgressSheets = visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.IN_PROGRESS
						|| sheet.getStatus() == ApplicationStatus.ACCEPTED
						|| sheet.getStatus() == ApplicationStatus.COMPLETION_SUBMITTED)
				.count();
		long awaitingActionSheets = visibleSheets.stream()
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
		double completionRate = goals.isEmpty() ? 0.0 : goals.stream()
				.map(Goal::getProgressPercentage).filter(value -> value != null)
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
		List<CycleTrend> trends = visibleSheets.stream()
				.collect(Collectors.groupingBy(GoalSheet::getPerformanceCycleId))
				.entrySet().stream()
				.map(entry -> {
					List<Goal> cycleGoals = entry.getValue().stream()
							.flatMap(sheet -> goalsBySheet.getOrDefault(sheet.getId(), List.of()).stream())
							.toList();
					double averageCompletion = cycleGoals.stream().map(Goal::getProgressPercentage)
							.filter(value -> value != null).mapToDouble(Double::doubleValue).average().orElse(0.0);
					double averageRating = cycleGoals.stream()
							.map(Goal::getRatingScaleId)
							.filter(java.util.Objects::nonNull)
							.map(ratingScalesById::get)
							.filter(java.util.Objects::nonNull)
							.map(RatingScale::getRatingValue)
							.filter(java.util.Objects::nonNull)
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
		List<PerformancePlan> scopedPlans = eligiblePerformancePlans(filters, visibleEmployeeIds,
				visibleSheets, allCycles);
		List<FeedbackTrend> feedbackTrends = feedbackTrends(filters, visibleEmployeeIds, visibleSheets,
				cyclesById, asOfDate);
		SelectedMeasure selectedMeasure = selectedMeasure(filters, scopedPlans, goals, feedbackTrends,
				measureOptions);
		StageAnalysis stageAnalysis = stageAnalysis(filters, visibleSheets, scopedPlans);
		VisualizationData visualization = visualizationData(filters.view(), trends, statuses, selectedMeasure,
				cycleStatuses, sheetSummaries);
		boolean canConfigureMeasures = analyticsMeasureConfigurationService.canManage(user);

		boolean recordFilterApplied = filters.cycleId() != null || filters.departmentCode() != null
				|| filters.category() != null || filters.status() != null || filters.managerId() != null
				|| filters.fromDate() != null || filters.toDate() != null;
		long reportEmployeeCount = recordFilterApplied
				? visibleSheets.stream().map(GoalSheet::getEmployeeId).filter(Objects::nonNull).distinct().count()
				: visibleEmployees.size();
		long overdueSheets = visibleSheets.stream().filter(sheet -> isOverdue(sheet, asOfDate)).count();
		long cancelledSheets = visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.CANCELLED).count();
		Summary summary = new Summary(reportEmployeeCount, visibleSheets.size(), goals.size(),
				goals.stream().filter(goal -> goal.getRatingScaleId() != null
						&& ratingScalesById.containsKey(goal.getRatingScaleId())).count(),
				completedSheets, inProgressSheets, awaitingActionSheets, overdueSheets, cancelledSheets,
				round(completionRate));
		String viewerName = employee == null ? user.getFirstname() : employee.getEmployeeName();
		String roleTitle = employee == null ? "Administrator" : employee.getPositionJobTitle();
		return new DashboardData(scope.type, scope.label, viewerName, roleTitle, asOfDate,
				summary, statuses, cycles, cycleStatuses, sheetSummaries, ratingDistribution, trends,
				filters.cycleId(), filters,
				departmentOptions, categoryOptions, managerOptions, statusOptions, selectedMeasure, stageAnalysis,
				visualization, feedbackTrends, measureOptions, canConfigureMeasures);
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

	private List<FeedbackTrend> feedbackTrends(DashboardFilters filters, Set<Long> visibleEmployeeIds,
			List<GoalSheet> visibleSheets, Map<Long, PerformanceCycle> cyclesById, LocalDate asOfDate) {
		FeedbackTrendWindow window = feedbackTrendWindow(filters, cyclesById, asOfDate);
		if (window == null) {
			return List.of();
		}

		Set<Long> recipientIds = new HashSet<>(visibleEmployeeIds);
		if (filters.cycleId() != null || filters.status() != null) {
			Set<Long> matchingSheetRecipients = visibleSheets.stream()
					.map(GoalSheet::getEmployeeId)
					.filter(Objects::nonNull)
					.collect(Collectors.toSet());
			recipientIds.retainAll(matchingSheetRecipients);
		}
		if (recipientIds.isEmpty()) {
			return List.of();
		}

		LocalDateTime start = window.startDate().atStartOfDay(BUSINESS_TIME_ZONE).toLocalDateTime();
		LocalDateTime endExclusive = window.endDate().plusDays(1)
				.atStartOfDay(BUSINESS_TIME_ZONE).toLocalDateTime();
		Map<YearMonth, FeedbackTrendAccumulator> monthly = new TreeMap<>();
		YearMonth firstMonth = YearMonth.from(window.startDate());
		YearMonth lastMonth = YearMonth.from(window.endDate());
		long monthCount = ChronoUnit.MONTHS.between(firstMonth, lastMonth) + 1;
		if (monthCount <= 120) {
			for (YearMonth month = firstMonth; !month.isAfter(lastMonth); month = month.plusMonths(1)) {
				monthly.put(month, new FeedbackTrendAccumulator());
			}
		}

		feedbackRepository.findByEmployeeIdInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
				recipientIds.stream().sorted().toList(), start, endExclusive).stream()
				.filter(feedback -> feedback.getEmployeeId() != null
						&& recipientIds.contains(feedback.getEmployeeId()))
				.filter(feedback -> feedback.getCreatedAt() != null
						&& !feedback.getCreatedAt().isBefore(start)
						&& feedback.getCreatedAt().isBefore(endExclusive))
				.filter(feedback -> !Boolean.TRUE.equals(feedback.getIsAnonymous())
						&& !"360".equalsIgnoreCase(feedback.getFeedbackSource()))
				.forEach(feedback -> monthly.computeIfAbsent(YearMonth.from(feedback.getCreatedAt()),
						ignored -> new FeedbackTrendAccumulator()).add(feedback));

		return monthly.entrySet().stream()
				.map(entry -> entry.getValue().toTrend(entry.getKey()))
				.toList();
	}

	private FeedbackTrendWindow feedbackTrendWindow(DashboardFilters filters,
			Map<Long, PerformanceCycle> cyclesById, LocalDate asOfDate) {
		PerformanceCycle cycle = filters.cycleId() == null ? null : cyclesById.get(filters.cycleId());
		LocalDate start = cycle == null ? null : cycle.getStartDate();
		LocalDate end = cycle == null ? null : cycle.getEndDate();
		if (filters.fromDate() != null && (start == null || filters.fromDate().isAfter(start))) {
			start = filters.fromDate();
		}
		if (filters.toDate() != null && (end == null || filters.toDate().isBefore(end))) {
			end = filters.toDate();
		}
		if (start == null && end == null) {
			end = asOfDate;
			start = YearMonth.from(end).minusMonths(11).atDay(1);
		} else if (start == null) {
			start = YearMonth.from(end).minusMonths(11).atDay(1);
		} else if (end == null) {
			end = asOfDate;
		}
		return start.isAfter(end) ? null : new FeedbackTrendWindow(start, end);
	}

	private static VisualizationData visualizationData(String requestedView, List<CycleTrend> trends,
			List<StatusCount> statuses, SelectedMeasure selectedMeasure, List<CycleStatus> cycleStatuses,
			List<SheetSummary> sheetSummaries) {
		String view = requestedView == null ? AnalyticsView.TABLE.name() : requestedView;
		long maxGoalSheets = trends.stream().mapToLong(CycleTrend::goalSheetCount).max().orElse(0);
		List<BarPoint> bars = trends.stream()
				.map(trend -> new BarPoint(trend.cycleName(), trend.goalSheetCount(),
						maxGoalSheets == 0 ? 0.0
								: roundHundredths(trend.goalSheetCount() * 100.0 / maxGoalSheets)))
				.toList();
		int chartTop = 30;
		int chartBottom = 190;
		int chartLeft = 40;
		int chartRight = 600;
		List<TrendPoint> lineChart = new ArrayList<>();
		for (int index = 0; index < trends.size(); index++) {
			CycleTrend trend = trends.get(index);
			int x = trends.size() == 1 ? chartLeft
					: chartLeft + (int) Math.round(index * (chartRight - chartLeft) / (double) (trends.size() - 1));
			double completion = Math.max(0.0, Math.min(100.0, trend.averageCompletion()));
			int y = chartBottom - (int) Math.round(completion * (chartBottom - chartTop) / 100.0);
			lineChart.add(new TrendPoint(trend.cycleName(), x, y, trend.averageCompletion()));
		}
		String linePoints = lineChart.stream().map(point -> point.x() + "," + point.y())
				.collect(Collectors.joining(" "));

		boolean ratingDistribution = "DISTRIBUTION".equals(selectedMeasure.key());
		String pieTitle = ratingDistribution ? "Released appraisal ratings" : "Review statuses";
		List<PieValue> pieValues = ratingDistribution
				? selectedMeasure.distribution().stream()
						.map(rating -> new PieValue(rating.ratingName(), rating.count())).toList()
				: statuses.stream().map(status -> new PieValue(status.status(), status.count())).toList();
		long total = pieValues.stream().mapToLong(PieValue::count).sum();
		double circumference = 2.0 * Math.PI * 40.0;
		List<String> colors = List.of("#253b80", "#3e9b75", "#f0a43c", "#c94c4c", "#8064a2", "#5087a8");
		double offset = 0.0;
		List<PieSlice> pieSlices = new ArrayList<>();
		for (int index = 0; index < pieValues.size(); index++) {
			PieValue value = pieValues.get(index);
			double length = total == 0 ? 0.0 : value.count() * circumference / total;
			pieSlices.add(new PieSlice(value.label(), value.count(), colors.get(index % colors.size()),
					roundHundredths(length) + " " + roundHundredths(circumference - length),
					-roundHundredths(offset), total == 0 ? 0.0
							: roundHundredths(value.count() * 100.0 / total)));
			offset += length;
		}
		List<GanttItem> ganttItems = ganttItems(cycleStatuses);
		List<CalendarMonth> calendarMonths = calendarMonths(cycleStatuses, sheetSummaries);
		PivotTable pivotTable = pivotTable(cycleStatuses, sheetSummaries);
		return new VisualizationData(view, bars, lineChart, linePoints, pieTitle, pieSlices,
				ganttItems, calendarMonths, pivotTable);
	}

	private static List<GanttItem> ganttItems(List<CycleStatus> cycles) {
		List<CycleStatus> datedCycles = cycles.stream()
				.filter(cycle -> cycle.startDate() != null && cycle.endDate() != null
						&& !cycle.endDate().isBefore(cycle.startDate()))
				.sorted(Comparator.comparing(CycleStatus::startDate).thenComparing(CycleStatus::name))
				.toList();
		if (datedCycles.isEmpty()) {
			return List.of();
		}
		LocalDate rangeStart = datedCycles.get(0).startDate();
		LocalDate rangeEnd = datedCycles.stream().map(CycleStatus::endDate)
				.max(LocalDate::compareTo).orElse(rangeStart);
		long rangeDays = Math.max(1, ChronoUnit.DAYS.between(rangeStart, rangeEnd) + 1);
		return datedCycles.stream()
				.map(cycle -> {
					double left = ChronoUnit.DAYS.between(rangeStart, cycle.startDate()) * 100.0 / rangeDays;
					double width = (ChronoUnit.DAYS.between(cycle.startDate(), cycle.endDate()) + 1)
							* 100.0 / rangeDays;
					return new GanttItem(cycle.id(), cycle.name(), cycle.year(), cycle.status(),
							cycle.startDate(), cycle.endDate(), roundHundredths(left),
							roundHundredths(width));
				})
				.toList();
	}

	private static List<CalendarMonth> calendarMonths(List<CycleStatus> cycles,
			List<SheetSummary> sheetSummaries) {
		Map<YearMonth, Map<LocalDate, List<CalendarEvent>>> eventsByMonth = new TreeMap<>();
		for (CycleStatus cycle : cycles) {
			if (cycle.startDate() != null) {
				addCalendarEvent(eventsByMonth, new CalendarEvent(cycle.startDate(), "Cycle start",
						cycle.name() + " starts"));
			}
			if (cycle.endDate() != null) {
				addCalendarEvent(eventsByMonth, new CalendarEvent(cycle.endDate(), "Cycle end",
						cycle.name() + " ends"));
			}
		}
		for (SheetSummary sheet : sheetSummaries) {
			if (sheet.deadline() != null && !"Cancelled".equalsIgnoreCase(sheet.status())) {
				String employee = sheet.employeeName() == null ? "Employee" : sheet.employeeName();
				String title = sheet.title() == null ? "Goal sheet" : sheet.title();
				addCalendarEvent(eventsByMonth, new CalendarEvent(sheet.deadline(), "Goal deadline",
						employee + " - " + title));
			}
		}
		return eventsByMonth.entrySet().stream()
				.map(entry -> calendarMonth(entry.getKey(), entry.getValue()))
				.toList();
	}

	private static void addCalendarEvent(Map<YearMonth, Map<LocalDate, List<CalendarEvent>>> eventsByMonth,
			CalendarEvent event) {
		YearMonth month = YearMonth.from(event.date());
		eventsByMonth.computeIfAbsent(month, ignored -> new TreeMap<>())
				.computeIfAbsent(event.date(), ignored -> new ArrayList<>())
				.add(event);
	}

	private static CalendarMonth calendarMonth(YearMonth month,
			Map<LocalDate, List<CalendarEvent>> eventsByDate) {
		List<CalendarDay> days = new ArrayList<>();
		int leadingDays = month.atDay(1).getDayOfWeek().getValue() - 1;
		for (int index = 0; index < leadingDays; index++) {
			days.add(new CalendarDay(null, List.of()));
		}
		for (int day = 1; day <= month.lengthOfMonth(); day++) {
			LocalDate date = month.atDay(day);
			List<CalendarEvent> events = eventsByDate.getOrDefault(date, List.of()).stream()
					.sorted(Comparator.comparing(CalendarEvent::type)
							.thenComparing(CalendarEvent::label, String.CASE_INSENSITIVE_ORDER))
					.toList();
			days.add(new CalendarDay(day, events));
		}
		while (days.size() % 7 != 0) {
			days.add(new CalendarDay(null, List.of()));
		}
		List<CalendarWeek> weeks = new ArrayList<>();
		for (int start = 0; start < days.size(); start += 7) {
			weeks.add(new CalendarWeek(List.copyOf(days.subList(start, start + 7))));
		}
		String label = month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
				+ " " + month.getYear();
		return new CalendarMonth(label, List.copyOf(weeks));
	}

	private static PivotTable pivotTable(List<CycleStatus> cycles, List<SheetSummary> sheetSummaries) {
		List<PivotColumn> columns = cycles.stream()
				.filter(cycle -> cycle.id() != null)
				.sorted(Comparator.comparing(CycleStatus::year, Comparator.nullsLast(Comparator.naturalOrder()))
						.thenComparing(CycleStatus::name, String.CASE_INSENSITIVE_ORDER))
				.map(cycle -> new PivotColumn(cycle.id(), cycle.name() + " (" + cycle.year() + ")"))
				.toList();
		List<String> departments = sheetSummaries.stream()
				.map(sheet -> sheet.department() == null || sheet.department().isBlank()
						? "Unassigned" : sheet.department())
				.distinct()
				.sorted(String.CASE_INSENSITIVE_ORDER)
				.toList();
		List<PivotRow> rows = departments.stream()
				.map(department -> {
					List<Long> counts = columns.stream()
							.map(column -> sheetSummaries.stream()
									.filter(sheet -> column.cycleId().equals(sheet.performanceCycleId()))
									.filter(sheet -> department.equals(sheet.department() == null
											|| sheet.department().isBlank() ? "Unassigned" : sheet.department()))
									.count())
							.toList();
					return new PivotRow(department, counts, counts.stream().mapToLong(Long::longValue).sum());
				})
				.toList();
		return new PivotTable(columns, rows);
	}

	private List<PerformancePlan> eligiblePerformancePlans(DashboardFilters filters, Set<Long> employeeIds,
			List<GoalSheet> visibleSheets, List<PerformanceCycle> allCycles) {
		if (filters.measure() == null || employeeIds.isEmpty()) {
			return List.of();
		}
		Map<Long, PerformanceCycle> eligibleCycles = allCycles.stream()
				.filter(cycle -> filters.cycleId() == null || filters.cycleId().equals(cycle.getId()))
				.filter(cycle -> overlapsDateFilter(cycle, filters))
				.filter(cycle -> cycle.getId() != null)
				.collect(Collectors.toMap(PerformanceCycle::getId, Function.identity(), (first, second) -> first));
		if (eligibleCycles.isEmpty()) {
			return List.of();
		}

		List<PerformancePlan> plans = performancePlanRepository.findByEmployeeIdInAndPerformanceCycleIdIn(
				employeeIds, eligibleCycles.keySet());
		plans = plans.stream()
				.filter(plan -> employeeIds.contains(plan.getEmployeeId())
						&& eligibleCycles.containsKey(plan.getPerformanceCycleId()))
				.toList();
		if (filters.status() != null) {
			Set<EmployeeCycle> visiblePairs = visibleSheets.stream()
					.map(sheet -> new EmployeeCycle(sheet.getEmployeeId(), sheet.getPerformanceCycleId()))
					.collect(Collectors.toSet());
			plans = plans.stream()
					.filter(plan -> visiblePairs.contains(new EmployeeCycle(plan.getEmployeeId(),
							plan.getPerformanceCycleId())))
					.toList();
		}
		return plans;
	}

	private SelectedMeasure selectedMeasure(DashboardFilters filters, List<PerformancePlan> plans,
			List<Goal> goals, List<FeedbackTrend> feedbackTrends, List<MeasureOption> measureOptions) {
		AnalyticsMeasure measure = AnalyticsMeasure.valueOf(filters.measure());
		String label = measureOptions.stream().filter(option -> option.key().equals(measure.name()))
				.map(MeasureOption::label).findFirst().orElseThrow(() ->
						new IllegalStateException("The selected analytics measure has no active definition."));
		if (measure == AnalyticsMeasure.GOAL_COUNT) {
			long count = goals.size();
			return new SelectedMeasure(measure.name(), label, count + " goals", count, List.of());
		}
		if (measure == AnalyticsMeasure.GOAL_COMPLETION_AVERAGE) {
			List<Double> completionValues = goals.stream().map(Goal::getProgressPercentage)
					.filter(Objects::nonNull).filter(Double::isFinite).toList();
			double average = completionValues.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
			return new SelectedMeasure(measure.name(), label, round(average) + "%", completionValues.size(),
					List.of());
		}
		if (measure == AnalyticsMeasure.FEEDBACK_COUNT) {
			long count = feedbackTrends.stream().mapToLong(FeedbackTrend::feedbackCount).sum();
			return new SelectedMeasure(measure.name(), label, count + " feedback entries", count, List.of());
		}

		List<Long> planIds = plans.stream().map(PerformancePlan::getId)
				.filter(Objects::nonNull).toList();
		List<BigDecimal> releasedRatings = planIds.isEmpty() ? List.of()
				: performanceReviewRepository.findByPerformancePlanIdInAndFinalRatingReleasedAtIsNotNull(planIds)
						.stream()
						.filter(review -> review.getFinalRatingReleasedAt() != null)
						.map(PerformanceReview::getConvergedRating)
						.filter(Objects::nonNull)
						.filter(rating -> rating.compareTo(BigDecimal.ONE) >= 0
								&& rating.compareTo(BigDecimal.valueOf(5)) <= 0)
						.toList();
		SelectedMeasure summarized = summarizeMeasure(measure, releasedRatings);
		return new SelectedMeasure(summarized.key(), label, summarized.value(),
				summarized.recordCount(), summarized.distribution());
	}

	private StageAnalysis stageAnalysis(DashboardFilters filters, List<GoalSheet> visibleSheets,
			List<PerformancePlan> plans) {
		if (filters.measure() == null) {
			return StageAnalysis.empty();
		}
		List<StageDuration> durations = new ArrayList<>();
		addStageDuration(durations, "Goal sheet preparation", visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() != ApplicationStatus.CANCELLED)
				.map(sheet -> elapsedDays(sheet.getCreatedAt(), sheet.getSubmittedAt(),
						"goal sheet", sheet.getId())));
		addStageDuration(durations, "Goal sheet approval", visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() != ApplicationStatus.CANCELLED)
				.map(sheet -> elapsedDays(sheet.getSubmittedAt(), sheet.getApprovedAt(),
						"goal sheet", sheet.getId())));

		List<Long> planIds = plans.stream().map(PerformancePlan::getId).filter(Objects::nonNull).toList();
		if (!planIds.isEmpty()) {
			List<PerformanceReview> reviews = performanceReviewRepository.findByPerformancePlanIdIn(planIds).stream()
					.filter(review -> planIds.contains(review.getPerformancePlanId()))
					.toList();
			addStageDuration(durations, "Appraisal preparation and sign-off", reviews.stream()
					.map(review -> elapsedDays(review.getCreatedAt(), review.getEmployeeSignedOffAt(),
							"appraisal", review.getId())));
			addStageDuration(durations, "Supervisor sign-off", reviews.stream()
					.map(review -> elapsedDays(review.getEmployeeSignedOffAt(), review.getSupervisorSignedOffAt(),
							"appraisal", review.getId())));
			addStageDuration(durations, "Final rating release", reviews.stream()
					.map(review -> elapsedDays(review.getSupervisorSignedOffAt(), review.getFinalRatingReleasedAt(),
							"appraisal", review.getId())));
		}

		durations.sort(Comparator.comparingDouble(StageDuration::averageDays).reversed()
				.thenComparing(StageDuration::stageName, String.CASE_INSENSITIVE_ORDER));
		if (durations.isEmpty()) {
			return StageAnalysis.empty();
		}
		StageDuration bottleneck = durations.get(0);
		return new StageAnalysis(bottleneck.stageName(), bottleneck.averageDays(), List.copyOf(durations));
	}

	private void addStageDuration(List<StageDuration> stageDurations, String stageName,
			java.util.stream.Stream<Double> samples) {
		List<Double> validSamples = samples.filter(Objects::nonNull).toList();
		if (!validSamples.isEmpty()) {
			double averageDays = validSamples.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
			stageDurations.add(new StageDuration(stageName, roundHundredths(averageDays), validSamples.size()));
		}
	}

	private Double elapsedDays(LocalDateTime start, LocalDateTime end, String recordType, Long recordId) {
		if (start == null || end == null) {
			return null;
		}
		if (end.isBefore(start)) {
			log.warn("Ignoring negative {} stage duration for record {}.", recordType, recordId);
			return null;
		}
		return Duration.between(start.atOffset(ZoneOffset.UTC), end.atOffset(ZoneOffset.UTC)).toSeconds() / 86_400.0;
	}

	private static SelectedMeasure summarizeMeasure(AnalyticsMeasure measure, List<BigDecimal> ratings) {
		BigDecimal sum = ratings.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
		long count = ratings.size();
		String label;
		String value;
		List<RatingCount> distribution = List.of();
		if (measure == AnalyticsMeasure.DISTRIBUTION) {
			Map<BigDecimal, Long> counts = ratings.stream()
					.map(BigDecimal::stripTrailingZeros)
					.collect(Collectors.groupingBy(Function.identity(), TreeMap::new, Collectors.counting()));
			distribution = counts.entrySet().stream()
					.map(entry -> new RatingCount(entry.getKey().doubleValue(),
							entry.getKey().toPlainString(), entry.getValue()))
					.toList();
		}
		switch (measure) {
		case COUNT -> {
			label = "Released appraisal count";
			value = Long.toString(count);
		}
		case SUM -> {
			label = "Sum of released final ratings";
			value = sum.stripTrailingZeros().toPlainString();
		}
		case DISTRIBUTION -> {
			label = "Released appraisal rating distribution";
			value = count + " released ratings";
		}
		case GOAL_COMPLETION_AVERAGE -> {
			label = AnalyticsMeasure.GOAL_COMPLETION_AVERAGE.defaultLabel();
			value = "0%";
		}
		case GOAL_COUNT -> {
			label = AnalyticsMeasure.GOAL_COUNT.defaultLabel();
			value = "0 goals";
		}
		case FEEDBACK_COUNT -> {
			label = AnalyticsMeasure.FEEDBACK_COUNT.defaultLabel();
			value = "0 feedback entries";
		}
		case AVERAGE -> {
			label = "Average released appraisal rating";
			value = count == 0 ? "0" : sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP)
					.stripTrailingZeros().toPlainString();
		}
		default -> throw new IllegalStateException("Unsupported analytics measure.");
		}
		return new SelectedMeasure(measure.name(), label, value, count, distribution);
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

	private static boolean overlapsDateFilter(PerformanceCycle cycle, DashboardFilters filters) {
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
			if (status.equalsIgnoreCase("OVERDUE")) {
				status = "OVERDUE";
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
		double completion = goals.stream().map(Goal::getProgressPercentage).filter(value -> value != null)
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
		if ("OVERDUE".equals(status)) {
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

	private static double roundHundredths(double value) {
		return Math.round(value * 100.0) / 100.0;
	}

	private record Scope(boolean allEmployees, Set<Long> employeeIds, String type, String label) {
	}

	private record EmployeeCycle(Long employeeId, Long cycleId) {
	}

	private record FeedbackTrendWindow(LocalDate startDate, LocalDate endDate) {
	}

	private static class FeedbackTrendAccumulator {
		private long feedbackCount;
		private long acknowledgedCount;
		private double ratingTotal;
		private long ratedCount;
		private final Set<Long> recipients = new HashSet<>();
		private final Set<Long> engagedRecipients = new HashSet<>();

		private void add(Feedback feedback) {
			feedbackCount++;
			recipients.add(feedback.getEmployeeId());
			if (Boolean.TRUE.equals(feedback.getAcknowledged())) {
				acknowledgedCount++;
				engagedRecipients.add(feedback.getEmployeeId());
			}
			Double rating = feedback.getRating();
			if (rating != null && Double.isFinite(rating)) {
				ratingTotal += rating;
				ratedCount++;
			}
		}

		private FeedbackTrend toTrend(YearMonth month) {
			String label = month.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
					+ " " + month.getYear();
			Double averageRating = ratedCount == 0 ? null : round(ratingTotal / ratedCount);
			double acknowledgementRate = feedbackCount == 0 ? 0.0
					: round(acknowledgedCount * 100.0 / feedbackCount);
			return new FeedbackTrend(label, feedbackCount, acknowledgedCount, acknowledgementRate,
					recipients.size(), engagedRecipients.size(), averageRating, ratedCount);
		}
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

	public record VisualizationData(String view, List<BarPoint> bars, List<TrendPoint> lineChart,
			String linePoints, String pieTitle, List<PieSlice> pieSlices, List<GanttItem> ganttItems,
			List<CalendarMonth> calendarMonths, PivotTable pivotTable) {
		private static VisualizationData empty() {
			return new VisualizationData(AnalyticsView.TABLE.name(), List.of(), List.of(), "",
					"Review statuses", List.of(), List.of(), List.of(), new PivotTable(List.of(), List.of()));
		}
	}

	public record BarPoint(String label, long goalSheetCount, double widthPercent) {
	}

	public record TrendPoint(String label, int x, int y, double averageCompletion) {
	}

	public record PieSlice(String label, long count, String color, String dashArray,
			double dashOffset, double sharePercent) {
	}

	public record GanttItem(Long cycleId, String cycleName, Integer year, String status,
			LocalDate startDate, LocalDate endDate, double leftPercent, double widthPercent) {
	}

	public record CalendarMonth(String label, List<CalendarWeek> weeks) {
	}

	public record CalendarWeek(List<CalendarDay> days) {
	}

	public record CalendarDay(Integer dayOfMonth, List<CalendarEvent> events) {
	}

	public record CalendarEvent(LocalDate date, String type, String label) {
	}

	public record PivotTable(List<PivotColumn> columns, List<PivotRow> rows) {
	}

	public record PivotColumn(Long cycleId, String label) {
	}

	public record PivotRow(String department, List<Long> cycleCounts, long total) {
	}

	private record PieValue(String label, long count) {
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
