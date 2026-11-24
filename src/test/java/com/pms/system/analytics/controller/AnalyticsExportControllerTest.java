package com.pms.system.analytics.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.analytics.service.AnalyticsAuditService;
import com.pms.system.analytics.service.AnalyticsExportService;
import com.pms.system.dashboard.service.DashboardService;

class AnalyticsExportControllerTest {

	@Test
	void filteredExcelExportUsesScopedDataAndRecordsExportActivity() throws Exception {
		DashboardService dashboardService = mock(DashboardService.class);
		AnalyticsAuditService auditService = mock(AnalyticsAuditService.class);
		AnalyticsExportService exportService = mock(AnalyticsExportService.class);
		AnalyticsExportController controller = new AnalyticsExportController(
				dashboardService, auditService, exportService);
		DashboardService.DashboardFilters filters = new DashboardService.DashboardFilters(2026L, "FIN", "Regular",
				"COMPLETED", 4L, LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"),
				"DISTRIBUTION", "PIE");
		when(dashboardService.getDashboardWithFilters("hr-user", filters)).thenReturn(dashboard(filters));
		byte[] file = { 1, 2, 3 };
		when(exportService.createExcel(any())).thenReturn(file);
		MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

		mockMvc.perform(get("/analytics/export.xlsx")
						.param("cycleId", "2026")
						.param("departmentCode", "FIN")
						.param("category", "Regular")
						.param("status", "COMPLETED")
						.param("managerId", "4")
						.param("fromDate", "2026-01-01")
						.param("toDate", "2026-12-31")
						.param("measure", "DISTRIBUTION")
						.param("view", "PIE")
						.principal(() -> "hr-user"))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
				.andExpect(header().string("Content-Disposition",
						org.hamcrest.Matchers.containsString("performance-analytics-report.xlsx")));
		verify(dashboardService).getDashboardWithFilters("hr-user", filters);
		ArgumentCaptor<AnalyticsExportService.ReportData> exportCaptor =
				ArgumentCaptor.forClass(AnalyticsExportService.ReportData.class);
		verify(exportService).createExcel(exportCaptor.capture());
		assertEquals("Performance Analytics Report", exportCaptor.getValue().title());
		assertEquals("hr-user", exportCaptor.getValue().generatedBy());
		assertEquals(filters, exportCaptor.getValue().dashboard().filters());
		verify(auditService).recordExport(org.mockito.ArgumentMatchers.eq("hr-user"),
				org.mockito.ArgumentMatchers.eq("Performance Analytics Report"),
				org.mockito.ArgumentMatchers.eq(filters), org.mockito.ArgumentMatchers.eq("EXCEL"),
				org.mockito.ArgumentMatchers.any(jakarta.servlet.http.HttpServletRequest.class));
	}

	@Test
	void exportRequiresAnAuthenticatedUser() {
		DashboardService dashboardService = mock(DashboardService.class);
		AnalyticsAuditService auditService = mock(AnalyticsAuditService.class);
		AnalyticsExportService exportService = mock(AnalyticsExportService.class);
		AnalyticsExportController controller = new AnalyticsExportController(
				dashboardService, auditService, exportService);

		org.junit.jupiter.api.Assertions.assertThrows(ResponseStatusException.class,
				() -> controller.exportExcel(null, null, null, null, null, null, null, null, null, null,
						new MockHttpServletRequest()));

		verifyNoInteractions(dashboardService, auditService, exportService);
	}

	private DashboardService.DashboardData dashboard(DashboardService.DashboardFilters filters) {
		return new DashboardService.DashboardData("organization", "Organization", "HR Admin", "Administrator",
				LocalDate.parse("2026-11-17"), new DashboardService.Summary(1, 0, 0, 0, 0, 0, 0, 0, 0, 0),
				java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(),
				java.util.List.of(),
				filters.cycleId(), filters, java.util.List.of(), java.util.List.of(), java.util.List.of(),
				java.util.List.of());
	}
}
