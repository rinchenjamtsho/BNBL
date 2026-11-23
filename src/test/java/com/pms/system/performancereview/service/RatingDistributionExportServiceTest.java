package com.pms.system.performancereview.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.util.List;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.pms.system.pms.dto.RatingDistributionDTO;

class RatingDistributionExportServiceTest {

	private final RatingDistributionExportService exportService = new RatingDistributionExportService();

	private RatingDistributionExportService.ReportData report() {
		return new RatingDistributionExportService.ReportData(
				List.of(new RatingDistributionDTO(4, 3, 100.0)), 3, "Annual Cycle (2026)",
				"2026-11-16 12:00:00 +06:00 (Asia/Thimphu)", "HR001");
	}

	@Test
	void excelIncludesReportMetadataAndFilteredDistribution() throws Exception {
		byte[] bytes = exportService.createExcel(report());
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
			var sheet = workbook.getSheetAt(0);
			assertTrue(sheet.getRow(0).getCell(0).getStringCellValue().contains("Released Rating Distribution"));
			assertTrue(sheet.getRow(1).getCell(0).getStringCellValue().contains("2026-11-16"));
			assertTrue(sheet.getRow(2).getCell(0).getStringCellValue().contains("HR001"));
			assertTrue(sheet.getRow(3).getCell(0).getStringCellValue().contains("Annual Cycle (2026)"));
			assertTrue(sheet.getRow(6).getCell(0).getNumericCellValue() == 4);
			assertTrue(sheet.getRow(6).getCell(1).getNumericCellValue() == 3);
		}
	}

	@Test
	void wordIncludesReportMetadataAndFilteredDistribution() throws Exception {
		byte[] bytes = exportService.createWord(report());
		try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
			String text = document.getParagraphs().stream().map(paragraph -> paragraph.getText())
					.reduce("", (left, right) -> left + " " + right);
			String tableText = document.getTables().get(0).getRows().stream()
					.flatMap(row -> row.getTableCells().stream())
					.map(cell -> cell.getText()).reduce("", (left, right) -> left + " " + right);
			assertTrue(text.contains("Released Rating Distribution"));
			assertTrue(text.contains("2026-11-16"));
			assertTrue(text.contains("HR001"));
			assertTrue(text.contains("Annual Cycle (2026)"));
			assertTrue(tableText.contains("4"));
			assertTrue(tableText.contains("3"));
			assertTrue(tableText.contains("Total released ratings"));
		}
	}

	@Test
	void pdfIncludesReportMetadataAndFilteredDistribution() throws Exception {
		byte[] bytes = exportService.createPdf(report());
		PdfReader reader = new PdfReader(bytes);
		try {
			String text = new PdfTextExtractor(reader).getTextFromPage(1);
			assertTrue(text.contains("Released Rating Distribution"));
			assertTrue(text.contains("2026-11-16"));
			assertTrue(text.contains("HR001"));
			assertTrue(text.contains("Annual Cycle (2026)"));
			assertTrue(text.contains("4"));
			assertTrue(text.contains("Total released ratings"));
		} finally {
			reader.close();
		}
	}
}
