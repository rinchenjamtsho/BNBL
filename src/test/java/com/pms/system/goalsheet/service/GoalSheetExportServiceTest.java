package com.pms.system.goalsheet.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.util.List;

import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.GoalReviewStatus;
import com.pms.system.enums.KpiStatus;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.GoalSheetDTO;

class GoalSheetExportServiceTest {

	private static final List<String> SCORECARD_HEADERS = List.of(
			"Objectives", "Measures", "Target", "Weightage", "Actual", "Rating", "Score",
			"Rating Guideline", "Rationale Details", "Remarks");

	private final GoalSheetExportService exportService = new GoalSheetExportService();

	@Test
	void excelUsesScorecardLayoutAndExportsGoalDataWithoutInternalFields() throws Exception {
		byte[] export = exportService.createExcel(goalSheet(), false);

		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(export))) {
			var sheet = workbook.getSheet("Goal Sheet");
			var headers = sheet.getRow(2);
			assertEquals(SCORECARD_HEADERS.size(), headers.getLastCellNum());
			for (int column = 0; column < SCORECARD_HEADERS.size(); column++) {
				assertEquals(SCORECARD_HEADERS.get(column), headers.getCell(column).getStringCellValue());
			}

			var goal = sheet.getRow(3);
			assertEquals("Loan portfolio growth", goal.getCell(0).getStringCellValue());
			assertEquals("Quarterly loan growth", goal.getCell(1).getStringCellValue());
			assertEquals("10 percent", goal.getCell(2).getStringCellValue());
			assertEquals(25.0, goal.getCell(3).getNumericCellValue());
			assertEquals(75.0, goal.getCell(4).getNumericCellValue());
			assertEquals("4", goal.getCell(5).getStringCellValue());
			assertEquals(100.0, goal.getCell(6).getNumericCellValue());
			assertTrue(goal.getCell(7).getStringCellValue().contains("5 - Outstanding"));
			assertTrue(goal.getCell(8).getStringCellValue().contains("Self-feedback: On target."));
			assertEquals("Review quarterly.", goal.getCell(9).getStringCellValue());

			var totalRow = sheet.getRow(8);
			assertEquals("TOTAL", totalRow.getCell(0).getStringCellValue());
			assertEquals(25.0, totalRow.getCell(3).getNumericCellValue());
			assertEquals(CellType.NUMERIC, totalRow.getCell(3).getCellType());
			assertTrue(sheet.getRow(10).getCell(0).getStringCellValue().contains("Scorecard owned by:"));
			assertTrue(sheet.getRow(11).getCell(0).getStringCellValue().contains("Alice Employee"));
			assertTrue(sheet.getRow(11).getCell(5).getStringCellValue().contains("Manager Supervisor"));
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
		byte[] export = exportService.createPdf(goalSheet(), true);

		assertTrue(export.length > 100);
		assertTrue(new String(export, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).startsWith("%PDF-"));
		assertFalse(new String(export, java.nio.charset.StandardCharsets.ISO_8859_1).contains("Print Goal Sheet"));
		PdfReader reader = new PdfReader(export);
		String pdfText = new PdfTextExtractor(reader).getTextFromPage(1, true);
		reader.close();
		assertTrue(pdfText.contains("Objectives"));
		assertTrue(pdfText.contains("Loan portfolio growth"));
		assertTrue(pdfText.contains("Scorecard owned by"));
		assertFalse(pdfText.contains("GOAL-2026001"));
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
		goal.setGoalTitle("Loan portfolio growth");
		goal.setDescription("Grow lending within policy.");
		goal.setMeasures("Quarterly loan growth");
		goal.setTarget("10 percent");
		goal.setWeightage(25.0);
		goal.setBscPerspectiveName("Financial");
		goal.setStrategicObjectiveName("Grow lending");
		goal.setOkrName("Increase quality loans");
		goal.setRatingGuideline("4 - Exceeds expectations");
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
		sheet.setStatus(ApplicationStatus.ACCEPTED);
		sheet.setGoals(List.of(goal));
		return sheet;
	}
}
