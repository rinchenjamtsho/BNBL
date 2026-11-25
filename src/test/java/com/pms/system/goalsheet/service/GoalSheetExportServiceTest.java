package com.pms.system.goalsheet.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.List;

import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.GoalReviewStatus;
import com.pms.system.enums.KpiStatus;
import com.pms.system.goalsheet.GoalSheetFinancialYear;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.GoalSheetDTO;

class GoalSheetExportServiceTest {

	private static final List<String> SCORECARD_HEADERS = List.of(
			"Objectives", "Measures", "Target", "Baseline / Calculation / Evidence",
			"Weightage", "Actual", "Rating", "Score",
			"Rating Guideline", "Rationale", "Rationale Details", "Remarks");

	private final GoalSheetExportService exportService = new GoalSheetExportService();

	@Test
	void excelUsesScorecardLayoutAndExportsGoalDataWithoutInternalFields() throws Exception {
		GoalSheetDTO source = goalSheet();
		source.setApprovedAt("2026-11-25T09:37:24");
		byte[] export = exportService.createExcel(source, false);

		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(export))) {
			var sheet = workbook.getSheet("Goal Sheet");
			String assessmentDate = sheet.getRow(1).getCell(sheet.getRow(1).getLastCellNum() - 2)
					.getStringCellValue();
			assertEquals("2026-11-25", assessmentDate);
			assertFalse(assessmentDate.contains("T"));
			assertEquals("2026-11-25T09:37:24", source.getApprovedAt());
			assertTrue(sheet.getRow(0).getCell(1).getStringCellValue()
					.contains("Financial year " + GoalSheetFinancialYear.nextFinancialYear()));
			var headers = sheet.getRow(2);
			assertEquals(SCORECARD_HEADERS.size(), headers.getLastCellNum());
			for (int column = 0; column < SCORECARD_HEADERS.size(); column++) {
				assertEquals(SCORECARD_HEADERS.get(column), headers.getCell(column).getStringCellValue());
			}

			var goal = sheet.getRow(3);
			assertEquals("Loan portfolio growth", goal.getCell(0).getStringCellValue());
			assertEquals("Quarterly loan growth", goal.getCell(1).getStringCellValue());
			assertEquals("10 percent", goal.getCell(2).getStringCellValue());
			assertTrue(goal.getCell(3).getStringCellValue().contains("Version: 2"));
			assertTrue(goal.getCell(3).getStringCellValue().contains("Primary BSC perspective: Financial"));
			assertTrue(goal.getCell(3).getStringCellValue().contains("Start date: 2026-01-01T09:00"));
			assertTrue(goal.getCell(3).getStringCellValue().contains("Due date: 2026-12-31T17:00"));
			assertFalse(goal.getCell(3).getStringCellValue().contains("Baseline:"));
			assertFalse(goal.getCell(3).getStringCellValue().contains("Unit:"));
			assertFalse(goal.getCell(3).getStringCellValue().contains("Sub-milestones:"));
			assertTrue(goal.getCell(3).getStringCellValue().contains("Completion evidence: https://evidence.example/report"));
			assertFalse(goal.getCell(3).getStringCellValue().contains("Calculation method:"));
			assertFalse(goal.getCell(3).getStringCellValue().contains("Evidence source:"));
			assertFalse(goal.getCell(3).getStringCellValue().contains("Blockers:"));
			assertEquals(25.0, goal.getCell(4).getNumericCellValue());
			assertEquals(75.0, goal.getCell(5).getNumericCellValue());
			assertEquals("4", goal.getCell(6).getStringCellValue());
			assertEquals(100.0, goal.getCell(7).getNumericCellValue());
			assertTrue(goal.getCell(8).getStringCellValue().contains("5 - Outstanding"));
			assertEquals("Delivery rationale.", goal.getCell(9).getStringCellValue());
			assertTrue(goal.getCell(10).getStringCellValue().contains("Self-feedback: On target."));
			assertEquals("Review quarterly.", goal.getCell(11).getStringCellValue());

			var totalRow = sheet.getRow(8);
			assertEquals("TOTAL", totalRow.getCell(0).getStringCellValue());
			assertEquals(25.0, totalRow.getCell(4).getNumericCellValue());
			assertEquals(CellType.NUMERIC, totalRow.getCell(4).getCellType());
			assertEquals(100.0, totalRow.getCell(7).getNumericCellValue());
			assertTrue(sheet.getRow(10).getCell(0).getStringCellValue().contains("Scorecard owned by:"));
			assertTrue(sheet.getRow(11).getCell(0).getStringCellValue().contains("Alice Employee"));
			assertTrue(sheet.getRow(11).getCell(6).getStringCellValue().contains("Goal Sheet Creator"));
			assertTrue(sheet.getRow(11).getCell(6).getStringCellValue().contains("Operations"));
			assertEquals(1, workbook.getAllPictures().size());

			assertFalse(sheetText(sheet).contains("GOAL-2026001"));
			assertFalse(sheetText(sheet).contains("Assigned Reviewer"));
			assertFalse(sheetText(sheet).contains("IN_PROGRESS"));
			assertFalse(sheetText(sheet).contains("ACCEPTED"));
		}
	}

	@Test
	void authorizedExcelExportKeepsTheSameScorecardColumns() throws Exception {
		byte[] export = exportService.createExcel(goalSheet(), true);

		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(export))) {
			var sheet = workbook.getSheet("Goal Sheet");
			assertEquals(SCORECARD_HEADERS.size(), sheet.getRow(2).getLastCellNum());
			assertEquals("Loan portfolio growth", sheet.getRow(3).getCell(0).getStringCellValue());
			assertFalse(sheetText(sheet).contains("Assigned Reviewer"));
		}
	}

	@Test
	void pdfExportProducesPdfWithScorecardLayoutContent() throws Exception {
		GoalSheetDTO source = goalSheet();
		source.setApprovedAt("2026-11-25T09:37:24");
		byte[] export = exportService.createPdf(source, true);

		assertTrue(export.length > 100);
		assertTrue(new String(export, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).startsWith("%PDF-"));
		assertFalse(new String(export, java.nio.charset.StandardCharsets.ISO_8859_1).contains("Print Goal Sheet"));
		PdfReader reader = new PdfReader(export);
		String pdfText = new PdfTextExtractor(reader).getTextFromPage(1, true);
		reader.close();
		assertTrue(pdfText.contains("Objectives"));
		assertTrue(pdfText.contains("Assessment Date: 2026-11-25"));
		assertFalse(pdfText.contains("2026-11-25T09:37:24"));
		assertTrue(pdfText.contains("Financial year " + GoalSheetFinancialYear.nextFinancialYear()));
		assertTrue(pdfText.contains("Loan portfolio growth"));
		assertTrue(pdfText.contains("Scorecard owned by"));
		assertTrue(pdfText.contains("Goal Sheet Creator"));
		assertTrue(pdfText.contains("Operations"));
		assertTrue(pdfText.contains("Rationale"));
		assertFalse(pdfText.contains("GOAL-2026001"));
	}

	@Test
	void wordExportIncludesScorecardContentAndOmitsInternalFields() throws Exception {
		byte[] export = exportService.createWord(goalSheet(), false);

		try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(export))) {
			String text = wordText(document);
			assertTrue(text.contains("Financial year " + GoalSheetFinancialYear.nextFinancialYear()));
			assertTrue(text.contains("Objectives"));
			assertTrue(text.contains("Loan portfolio growth"));
			assertTrue(text.contains("75.0%"));
			assertTrue(text.contains("Self-feedback: On target."));
			assertTrue(text.contains("Scorecard owned by"));
			assertTrue(text.contains("Goal Sheet Creator"));
			assertTrue(text.contains("Operations"));
			assertFalse(text.contains("GOAL-2026001"));
			assertFalse(text.contains("Assigned Reviewer"));
			assertFalse(text.contains("IN_PROGRESS"));
			assertFalse(text.contains("ACCEPTED"));
		}
	}

	@Test
	void executiveApprovalSignatureUsesSupervisorInsteadOfGoalSheetCreator() throws Exception {
		GoalSheetDTO sheet = goalSheet();
		sheet.setEmployeeDesignation("Chief - Finance");

		byte[] export = exportService.createExcel(sheet, false);

		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(export))) {
			String approval = workbook.getSheet("Goal Sheet").getRow(11).getCell(6).getStringCellValue();
			assertTrue(approval.contains("Manager Supervisor"));
			assertFalse(approval.contains("Goal Sheet Creator"));
		}
	}

	@Test
	void corporateScorecardExportUsesManualObjectiveScoresAndWorkbookColumns() throws Exception {
		GoalSheetDTO corporateSheet = corporateSheet();
		byte[] export = exportService.createExcel(corporateSheet, false);

		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(export))) {
			var sheet = workbook.getSheet("Goal Sheet");
			List<String> headers = List.of(
					"Objectives", "Measures", "Target", "Baseline / Calculation / Evidence",
					"Weightage", "Actual", "Rating", "Score",
					"Rating Guideline", "Rationale", "Remarks");
			for (int column = 0; column < headers.size(); column++) {
				assertEquals(headers.get(column), sheet.getRow(2).getCell(column).getStringCellValue());
			}

			var goal = sheet.getRow(3);
			assertEquals("Portfolio growth", goal.getCell(0).getStringCellValue());
			assertEquals("FY delivery", goal.getCell(1).getStringCellValue());
			assertEquals("Grow 8%", goal.getCell(2).getStringCellValue());
			assertEquals(30.0, goal.getCell(4).getNumericCellValue());
			assertEquals("7.5%", goal.getCell(5).getStringCellValue());
			assertEquals("4", goal.getCell(6).getStringCellValue());
			assertEquals(1.2, goal.getCell(7).getNumericCellValue(), 0.001);
			assertTrue(goal.getCell(8).getStringCellValue().contains("5 - Outstanding"));
			assertEquals("Exceeded target", goal.getCell(9).getStringCellValue());
			assertEquals("Audited", goal.getCell(10).getStringCellValue());
			assertEquals(1.2, sheet.getRow(8).getCell(7).getNumericCellValue(), 0.001);
		}

		byte[] pdf = exportService.createPdf(corporateSheet, false);
		PdfReader reader = new PdfReader(pdf);
		String pdfText = new PdfTextExtractor(reader).getTextFromPage(1, true);
		reader.close();
		assertTrue(pdfText.contains("Corporate Scorecard Assessment"));
		assertTrue(pdfText.contains("Actual"));
		assertTrue(pdfText.contains("Rating Guideline"));
		assertTrue(pdfText.contains("Rationale"));
		assertTrue(pdfText.contains("Exceeded target"));
	}

	@Test
	void authorizedCorporateExportsIncludeAssignedAppraiserColumn() throws Exception {
		GoalSheetDTO corporateSheet = corporateSheet();
		corporateSheet.getGoals().get(0).setAssignedEmployeeName("Assigned Reviewer");

		byte[] excel = exportService.createExcel(corporateSheet, true);
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
			var sheet = workbook.getSheet("Goal Sheet");
			assertEquals("Assigned To", sheet.getRow(2).getCell(11).getStringCellValue());
			assertEquals("Assigned Reviewer", sheet.getRow(3).getCell(11).getStringCellValue());
		}

		byte[] pdf = exportService.createPdf(corporateSheet, true);
		PdfReader reader = new PdfReader(pdf);
		String pdfText = new PdfTextExtractor(reader).getTextFromPage(1, true);
		reader.close();
		assertTrue(pdfText.contains("Assigned To"));
		assertTrue(pdfText.contains("Assigned Reviewer"));

		byte[] word = exportService.createWord(corporateSheet, true);
		try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(word))) {
			String text = wordText(document);
			assertTrue(text.contains("Assigned To"));
			assertTrue(text.contains("Assigned Reviewer"));
		}
	}

	private static String wordText(XWPFDocument document) {
		StringBuilder text = new StringBuilder();
		document.getParagraphs().forEach(paragraph -> text.append(paragraph.getText()).append(' '));
		document.getTables().forEach(table -> table.getRows().forEach(row ->
				row.getTableCells().forEach(cell -> text.append(cell.getText()).append(' '))));
		return text.toString();
	}

	private static String sheetText(org.apache.poi.ss.usermodel.Sheet sheet) {
		StringBuilder text = new StringBuilder();
		for (int rowIndex = 0; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
			var row = sheet.getRow(rowIndex);
			if (row == null) {
				continue;
			}
			for (int column = 0; column < row.getLastCellNum(); column++) {
				if (row.getCell(column) != null) {
					text.append(row.getCell(column).toString()).append(' ');
				}
			}
		}
		return text.toString();
	}

	private static GoalSheetDTO goalSheet() {
		GoalDTO goal = new GoalDTO();
		goal.setId(100L);
		goal.setGoalCode("GOAL-2026001");
		goal.setVersionNumber(2);
		goal.setGoalTitle("Loan portfolio growth");
		goal.setDescription("Grow lending within policy.");
		goal.setMeasures("Quarterly loan growth");
		goal.setTarget("10 percent");
		goal.setBscPerspectiveName("Financial");
		goal.setStartDate("2026-01-01T09:00");
		goal.setDeadline("2026-12-31T17:00");
		goal.setUnit("Percent");
		goal.setSubMilestones("Q1 baseline\nQ2 review");
		goal.setBaseline("5 percent");
		goal.setCalculationMethod("HIGHER_IS_BETTER");
		goal.setEvidenceSource("Monthly operations report");
		goal.setCompletionEvidence("https://evidence.example/report");
		goal.setBlockers("Awaiting data");
		goal.setWeightage(25.0);
		goal.setBscPerspectiveName("Financial");
		goal.setStrategicObjectiveName("Grow lending");
		goal.setOkrName("Increase quality loans");
		goal.setRatingGuideline("4 - Exceeds expectations");
		goal.setRationale("Delivery rationale.");
		goal.setRating1Description("Unsatisfactory");
		goal.setRating2Description("Needs improvement");
		goal.setRating3Description("Meets expectations");
		goal.setRating4Description("Exceeds expectations");
		goal.setRating5Description("Outstanding");
		goal.setSelfRatingDone("3 - Meets expectations");
		goal.setSelfFeedback("On target.");
		goal.setRatingDone("4 - Exceeds expectations");
		goal.setWeightedScore(100.0);
		goal.setProgressPercentage(75.0);
		goal.setAssignedEmployeeName("Assigned Reviewer");
		goal.setRemarks("Review quarterly.");
		goal.setEmployeeReviewStatus(GoalReviewStatus.ACCEPTED);
		goal.setEmployeeReviewComments("Confirmed.");
		goal.setStatus(KpiStatus.IN_PROGRESS);

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setSheetCode("GS-2026-001");
		sheet.setSheetTitle("Annual goals");
		sheet.setEmployeeName("Alice Employee");
		sheet.setEmployeeDesignation("Manager");
		sheet.setDepartmentName("Lending");
		sheet.setPerformanceCycleName("2026 cycle");
		sheet.setPerformanceYear(2026);
		sheet.setSupervisorName("Manager Supervisor");
		sheet.setSupervisorDesignation("Supervisor");
		sheet.setSupervisorDepartmentName("Administration");
		sheet.setCreatorName("Goal Sheet Creator");
		sheet.setCreatorDesignation("Goal Setter");
		sheet.setCreatorDepartmentName("Operations");
		sheet.setStatus(ApplicationStatus.ACCEPTED);
		sheet.setGoals(List.of(goal));
		return sheet;
	}

	private static GoalSheetDTO corporateSheet() {
		GoalDTO goal = new GoalDTO();
		goal.setGoalTitle("Portfolio growth");
		goal.setMeasures("FY delivery");
		goal.setTarget("Grow 8%");
		goal.setWeightage(30.0);
		goal.setActualValue("7.5%");
		goal.setManualScore(new BigDecimal("4.25"));
		goal.setRatingDone("4 - Exceeds expectations");
		goal.setWeightedScore(1.2);
		goal.setRating1Description("Below expectations");
		goal.setRating2Description("Partially meets expectations");
		goal.setRating3Description("Meets expectations");
		goal.setRating4Description("Exceeds expectations");
		goal.setRating5Description("Outstanding");
		goal.setRationale("Exceeded target");
		goal.setRemarks("Audited");

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		sheet.setSheetTitle("Corporate scorecard");
		sheet.setEmployeeName("Alice Employee");
		sheet.setEmployeeDesignation("Manager");
		sheet.setPerformanceYear(2026);
		sheet.setGoals(List.of(goal));
		return sheet;
	}
}
