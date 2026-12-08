package com.pms.system.reports.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.pms.system.reports.service.PmsReportExportService;
import com.pms.system.reports.service.PmsReportService;
import com.pms.system.reports.service.PmsReportService.ReportData;
import com.pms.system.reports.service.PmsReportService.ReportFilters;
import com.pms.system.reports.service.PmsReportService.ReportOptions;

class PmsReportControllerTest {

	@Test
	void bindsCombinedQueryFiltersForTheSelectedReportPage() throws Exception {
		PmsReportService reportService = mock(PmsReportService.class);
		PmsReportExportService exportService = mock(PmsReportExportService.class);
		ReportFilters reportFilters = new ReportFilters(2026L, 2026, "FIN", 7L, "Alice", "FIN-ANALYST",
				"COMPLETED", "COMPLETED", 2.0, 4.5, 25, null, null);
		ReportData report = new ReportData("employee-performance", "Employee Performance Report",
				List.of("Employee"), List.of(List.of("Alice")), reportFilters, "BNB");
		when(reportService.generate(eq("employee-performance"), any(ReportFilters.class), eq("reporter")))
				.thenReturn(report);
		when(reportService.getOptions("reporter")).thenReturn(
				new ReportOptions(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of()));
		when(reportService.getReportLinks()).thenReturn(List.of());
		MockMvc mvc = MockMvcBuilders.standaloneSetup(new PmsReportController(reportService, exportService)).build();

		mvc.perform(get("/reports/employee-performance")
						.param("performanceCycleId", "2026")
						.param("financialYear", "2026")
						.param("departmentCode", "FIN")
						.param("employeeId", "7")
						.param("employeeName", "Alice")
						.param("designationCode", "FIN-ANALYST")
						.param("goalStatus", "COMPLETED")
						.param("appraisalStatus", "COMPLETED")
						.param("minimumRating", "2.0")
						.param("maximumRating", "4.5")
						.param("employeeLimit", "25")
						.principal(() -> "reporter"))
				.andExpect(status().isOk())
				.andExpect(view().name("reports/employee-performance"));

		var captured = org.mockito.ArgumentCaptor.forClass(ReportFilters.class);
		verify(reportService).generate(eq("employee-performance"), captured.capture(), eq("reporter"));
		assertEquals(2026L, captured.getValue().performanceCycleId());
		assertEquals(2026, captured.getValue().financialYear());
		assertEquals("FIN", captured.getValue().departmentCode());
		assertEquals("Alice", captured.getValue().employeeName());
		assertEquals(25, captured.getValue().employeeLimit());
	}
}
