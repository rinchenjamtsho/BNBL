package com.pms.system.reports.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.dashboard.service.DashboardService;
import com.pms.system.analytics.service.AnalyticsAuditService;
import com.pms.system.reports.service.PmsReportService;

class ReportsControllerTest {

	@Test
	void rendersScopedReportDataForAuthenticatedUser() {
		DashboardService dashboardService = org.mockito.Mockito.mock(DashboardService.class);
		AnalyticsAuditService auditService = org.mockito.Mockito.mock(AnalyticsAuditService.class);
		PmsReportService pmsReportService = org.mockito.Mockito.mock(PmsReportService.class);
		ReportsController controller = new ReportsController(dashboardService, auditService, pmsReportService);
		ExtendedModelMap model = new ExtendedModelMap();
		MockHttpServletRequest request = new MockHttpServletRequest();
		DashboardService.DashboardFilters filters = new DashboardService.DashboardFilters(2026L, null, null, null,
				null, null, null, "AVERAGE");
		org.mockito.Mockito.when(dashboardService.getDashboardWithFilters("reporter", filters)).thenReturn(null);

		String view = controller.reports(2026L, null, null, null, null, null, null, null,
				() -> "reporter", model, request);

		assertEquals("reports/reports", view);
		assertEquals("reporter", model.getAttribute("generatedBy"));
		assertNotNull(model.getAttribute("generatedAt"));
		verify(dashboardService).getDashboardWithFilters("reporter", filters);
		org.mockito.Mockito.verify(auditService)
				.recordView("reporter", "Employee Performance Summary", filters, request);
	}

	@Test
	void rejectsUnauthenticatedReportAccess() {
		ReportsController controller = new ReportsController(org.mockito.Mockito.mock(DashboardService.class),
				org.mockito.Mockito.mock(AnalyticsAuditService.class),
				org.mockito.Mockito.mock(PmsReportService.class));

		assertThrows(ResponseStatusException.class,
				() -> controller.reports(null, null, null, null, null, null, null, null, null, new ExtendedModelMap(),
						new MockHttpServletRequest()));
	}
}
