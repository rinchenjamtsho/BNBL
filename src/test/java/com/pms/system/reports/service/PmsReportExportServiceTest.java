package com.pms.system.reports.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.pms.system.reports.service.PmsReportService.ReportData;
import com.pms.system.reports.service.PmsReportService.ReportFilters;

class PmsReportExportServiceTest {

	@Test
	void exportsReportRowsToExcelAndPdf() throws Exception {
		PmsReportExportService exportService = new PmsReportExportService();
		ReportData report = new ReportData("goal-achievement", "Goal Achievement Report",
				List.of("Goal ID", "Achievement %"), List.of(List.of("G-1", "75.00%")),
				ReportFilters.empty(), "BNB");

		byte[] excel = exportService.createExcel(report, "reporter");
		byte[] pdf = exportService.createPdf(report, "reporter");

		assertTrue(excel.length > 100);
		assertTrue(excel[0] == 'P' && excel[1] == 'K');
		assertTrue(new String(pdf, 0, 4, java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF"));
	}
}
