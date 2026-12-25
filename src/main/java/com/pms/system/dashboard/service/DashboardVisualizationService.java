package com.pms.system.dashboard.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.pms.system.analytics.service.AnalyticsView;
import com.pms.system.dashboard.service.DashboardService.CycleStatus;
import com.pms.system.dashboard.service.DashboardService.CycleTrend;
import com.pms.system.dashboard.service.DashboardService.SelectedMeasure;
import com.pms.system.dashboard.service.DashboardService.SheetSummary;
import com.pms.system.dashboard.service.DashboardService.StatusCount;

@Service
public class DashboardVisualizationService {

	public VisualizationData create(String requestedView, List<CycleTrend> trends,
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

	private static double roundHundredths(double value) {
		return Math.round(value * 100.0) / 100.0;
	}

	public record VisualizationData(String view, List<BarPoint> bars, List<TrendPoint> lineChart,
			String linePoints, String pieTitle, List<PieSlice> pieSlices, List<GanttItem> ganttItems,
			List<CalendarMonth> calendarMonths, PivotTable pivotTable) {
		public static VisualizationData empty() {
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
}
