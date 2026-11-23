package com.pms.system.analytics.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.pms.system.dashboard.service.DashboardService;

class AnalyticsExportServiceTest {

	private final AnalyticsExportService exportService = new AnalyticsExportService();

	private AnalyticsExportService.ReportData report() {
		DashboardService.DashboardData dashboard = new DashboardService.DashboardData(
				"organization", "Organization", "HR Admin", "Administrator",
				java.time.LocalDate.parse("2026-11-17"),
				new DashboardService.Summary(1, 1, 2, 1, 1, 0, 0, 2, 1, 75.0),
				List.of(new DashboardService.StatusCount("Completed", 1)),
				List.of(new DashboardService.CycleOption(2026L, "Annual Cycle", 2026)),
				List.of(new DashboardService.CycleStatus(2026L, "Annual Cycle", 2026, "In progress", 1)),
				List.of(new DashboardService.SheetSummary(10L, "GS-10", "Annual Goals", "Employee One",
						"Analyst", "Finance", "Annual Cycle", "Completed", 2, 1, 75.0, "2026-11-17")),
				List.of(new DashboardService.RatingCount(3.0, "Good", 1)),
				List.of(new DashboardService.CycleTrend(2026L, "Annual Cycle", 75.0, 3.0, 1)),
				2026L,
				new DashboardService.DashboardFilters(2026L, "FIN", "Regular", "COMPLETED", 4L,
						java.time.LocalDate.parse("2026-01-01"), java.time.LocalDate.parse("2026-12-31")),
				List.of(new DashboardService.DepartmentOption("FIN", "Finance")),
				List.of(new DashboardService.CategoryOption("Regular", "Regular")), List.of(),
				List.of("COMPLETED"),
				new DashboardService.SelectedMeasure("DISTRIBUTION", "Released appraisal rating distribution",
						"1 released ratings", 1, List.of(new DashboardService.RatingCount(4.0, "4", 1))),
				new DashboardService.StageAnalysis("Supervisor sign-off", 3.0,
						List.of(new DashboardService.StageDuration("Supervisor sign-off", 3.0, 1))));
		return new AnalyticsExportService.ReportData("Performance Analytics Report",
				"2026-11-17 12:00:00 +06:00 (Asia/Thimphu)", "HR001",
				"Cycle=2026; Department=FIN; Category=Regular; Status=COMPLETED; Manager=4; From=2026-01-01; To=2026-12-31",
				dashboard);
	}

	private DashboardService.DashboardData dashboardWithVisualization(
			DashboardService.VisualizationData visualization) {
		DashboardService.DashboardData base = report().dashboard();
		return new DashboardService.DashboardData(base.scope(), base.scopeLabel(), base.viewerName(),
				base.roleTitle(), base.asOfDate(), base.summary(), base.statuses(), base.cycles(),
				base.cycleStatuses(), base.goalSheets(), base.ratingDistribution(), base.trends(),
				base.selectedCycleId(), base.filters(), base.departments(), base.categories(), base.managers(),
				base.statusesAvailable(), base.selectedMeasure(), base.stageAnalysis(), visualization);
	}

	private DashboardService.DashboardData dashboardWithFeedbackTrends(
			List<DashboardService.FeedbackTrend> feedbackTrends) {
		DashboardService.DashboardData base = report().dashboard();
		return new DashboardService.DashboardData(base.scope(), base.scopeLabel(), base.viewerName(),
				base.roleTitle(), base.asOfDate(), base.summary(), base.statuses(), base.cycles(),
				base.cycleStatuses(), base.goalSheets(), base.ratingDistribution(), base.trends(),
				base.selectedCycleId(), base.filters(), base.departments(), base.categories(), base.managers(),
				base.statusesAvailable(), base.selectedMeasure(), base.stageAnalysis(), base.visualization(),
				feedbackTrends);
	}

	@Test
	void excelIncludesMetadataAndEveryFilteredReportSection() throws Exception {
		byte[] bytes = exportService.createExcel(report());
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
			StringBuilder text = new StringBuilder();
			for (var row : workbook.getSheetAt(0)) {
				for (var cell : row) {
					text.append(' ').append(cell.toString());
				}
			}
			assertTrue(text.toString().contains("Performance Analytics Report"));
			assertTrue(text.toString().contains("2026-11-17 12:00:00"));
			assertTrue(text.toString().contains("HR001"));
			assertTrue(text.toString().contains("Department=FIN"));
			assertTrue(text.toString().contains("Appraisal status"));
			assertTrue(text.toString().contains("Performance cycle status"));
			assertTrue(text.toString().contains("In progress"));
			assertTrue(text.toString().contains("Overdue reviews"));
			assertTrue(text.toString().contains("Cancelled reviews"));
			assertTrue(text.toString().contains("Goal rating distribution"));
			assertTrue(text.toString().contains("Released appraisal rating distribution"));
			assertTrue(text.toString().contains("Selected visualization"));
			assertTrue(text.toString().contains("Appraisal stage durations"));
			assertTrue(text.toString().contains("Supervisor sign-off"));
			assertTrue(text.toString().contains("Historical trends"));
			assertTrue(text.toString().contains("Feedback and engagement trends"));
			assertTrue(text.toString().contains("Employee One"));
		}
	}

	@Test
	void wordIncludesMetadataAndFilteredEmployeeSummary() throws Exception {
		byte[] bytes = exportService.createWord(report());
		try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
			String text = document.getParagraphs().stream().map(paragraph -> paragraph.getText())
					.reduce("", (left, right) -> left + " " + right);
			String tableText = document.getTables().stream()
					.flatMap(table -> table.getRows().stream())
					.flatMap(row -> row.getTableCells().stream())
					.map(cell -> cell.getText()).reduce("", (left, right) -> left + " " + right);
			assertTrue(text.contains("Performance Analytics Report"));
			assertTrue(text.contains("2026-11-17 12:00:00"));
			assertTrue(text.contains("HR001"));
			assertTrue(text.contains("Department=FIN"));
			assertTrue(tableText.contains("Employee One"));
			assertTrue(tableText.contains("Overdue reviews"));
			assertTrue(tableText.contains("Cancelled reviews"));
			assertTrue(tableText.contains("Annual Cycle"));
			assertTrue(text.contains("Performance cycle status"));
			assertTrue(text.contains("Goal rating distribution"));
			assertTrue(text.contains("Released appraisal rating distribution"));
			assertTrue(text.contains("Appraisal stage durations"));
			assertTrue(text.contains("Feedback and engagement trends"));
			assertTrue(tableText.contains("Supervisor sign-off"));
		}
	}

	@Test
	void pdfIncludesMetadataAndFilteredEmployeeSummary() throws Exception {
		PdfReader reader = new PdfReader(exportService.createPdf(report()));
		try {
			StringBuilder text = new StringBuilder();
			for (int page = 1; page <= reader.getNumberOfPages(); page++) {
				text.append(new PdfTextExtractor(reader).getTextFromPage(page)).append(' ');
			}
			assertTrue(text.toString().contains("Performance Analytics Report"));
			assertTrue(text.toString().contains("2026-11-17 12:00:00"));
			assertTrue(text.toString().contains("HR001"));
			assertTrue(text.toString().contains("Department=FIN"));
			assertTrue(text.toString().contains("Employee One"));
			assertTrue(text.toString().contains("Overdue reviews"));
			assertTrue(text.toString().contains("Cancelled reviews"));
			assertTrue(text.toString().contains("Performance cycle status"));
			assertTrue(text.toString().contains("Annual Cycle"));
			assertTrue(text.toString().contains("Appraisal stage durations"));
			assertTrue(text.toString().contains("Feedback and engagement trends"));
			assertTrue(text.toString().contains("Supervisor sign-off"));
		} finally {
			reader.close();
		}
	}

	@Test
	void exportsSelectedGanttCalendarAndPivotDetails() throws Exception {
		DashboardService.VisualizationData gantt = new DashboardService.VisualizationData("GANTT",
				List.of(), List.of(), "", "", List.of(),
				List.of(new DashboardService.GanttItem(2026L, "Annual Cycle", 2026, "In progress",
						LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"), 0.0, 100.0)),
				List.of(), new DashboardService.PivotTable(List.of(), List.of()));
		byte[] excel = exportService.createExcel(new AnalyticsExportService.ReportData("Report", "now",
				"HR001", "Cycle=2026", dashboardWithVisualization(gantt)));
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
			StringBuilder allText = new StringBuilder();
			for (var row : workbook.getSheetAt(0)) {
				for (var cell : row) {
					allText.append(' ').append(cell);
				}
			}
			assertTrue(allText.toString().contains("Cycle Gantt timeline"));
			assertTrue(allText.toString().contains("Annual Cycle"));
		}

		DashboardService.CalendarEvent deadline = new DashboardService.CalendarEvent(
				LocalDate.parse("2026-11-17"), "Goal deadline", "Employee One - Annual Goals");
		DashboardService.VisualizationData calendar = new DashboardService.VisualizationData("CALENDAR",
				List.of(), List.of(), "", "", List.of(), List.of(),
				List.of(new DashboardService.CalendarMonth("November 2026",
						List.of(new DashboardService.CalendarWeek(List.of(
								new DashboardService.CalendarDay(17, List.of(deadline))))))),
				new DashboardService.PivotTable(List.of(), List.of()));
		try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(exportService.createWord(
				new AnalyticsExportService.ReportData("Report", "now", "HR001", "Cycle=2026",
						dashboardWithVisualization(calendar)))))) {
			String text = document.getParagraphs().stream().map(paragraph -> paragraph.getText())
					.reduce("", (left, right) -> left + " " + right);
			String tableText = document.getTables().stream().flatMap(table -> table.getRows().stream())
					.flatMap(row -> row.getTableCells().stream()).map(cell -> cell.getText())
					.reduce("", (left, right) -> left + " " + right);
			assertTrue(text.contains("Cycle and goal deadline calendar"));
			assertTrue(tableText.contains("Employee One - Annual Goals"));
		}

		DashboardService.VisualizationData pivot = new DashboardService.VisualizationData("PIVOT",
				List.of(), List.of(), "", "", List.of(), List.of(), List.of(),
				new DashboardService.PivotTable(
						List.of(new DashboardService.PivotColumn(2026L, "Annual Cycle (2026)")),
						List.of(new DashboardService.PivotRow("Finance", List.of(1L), 1))));
		PdfReader reader = new PdfReader(exportService.createPdf(new AnalyticsExportService.ReportData(
				"Report", "now", "HR001", "Cycle=2026", dashboardWithVisualization(pivot))));
		try {
			StringBuilder text = new StringBuilder();
			for (int page = 1; page <= reader.getNumberOfPages(); page++) {
				text.append(new PdfTextExtractor(reader).getTextFromPage(page)).append(' ');
			}
			assertTrue(text.toString().contains("Goal sheets by department and cycle"));
			assertTrue(text.toString().contains("Finance"));
			assertTrue(text.toString().contains("Annual Cycle (2026)"));
		} finally {
			reader.close();
		}
	}

	@Test
	void exportsFeedbackEngagementTrendDataInEveryFormat() throws Exception {
		DashboardService.FeedbackTrend trend = new DashboardService.FeedbackTrend(
				"May 2026", 2, 1, 50.0, 1, 1, 4.5, 2);
		AnalyticsExportService.ReportData report = new AnalyticsExportService.ReportData(
				"Report", "now", "HR001", "Cycle=2026",
				dashboardWithFeedbackTrends(List.of(trend)));

		byte[] excel = exportService.createExcel(report);
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
			StringBuilder text = new StringBuilder();
			for (var row : workbook.getSheetAt(0)) {
				for (var cell : row) {
					text.append(' ').append(cell);
				}
			}
			assertTrue(text.toString().contains("Feedback and engagement trends"));
			assertTrue(text.toString().contains("May 2026"));
			assertTrue(text.toString().contains("4.5"));
		}

		try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(exportService.createWord(report)))) {
			String text = document.getTables().stream().flatMap(table -> table.getRows().stream())
					.flatMap(row -> row.getTableCells().stream()).map(cell -> cell.getText())
					.reduce("", (left, right) -> left + " " + right);
			assertTrue(text.contains("May 2026"));
			assertTrue(text.contains("4.5"));
		}

		PdfReader reader = new PdfReader(exportService.createPdf(report));
		try {
			StringBuilder text = new StringBuilder();
			for (int page = 1; page <= reader.getNumberOfPages(); page++) {
				text.append(new PdfTextExtractor(reader).getTextFromPage(page)).append(' ');
			}
			assertTrue(text.toString().contains("May 2026"));
			assertTrue(text.toString().contains("4.5"));
		} finally {
			reader.close();
		}
	}
}
