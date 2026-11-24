package com.pms.system.analytics.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.dashboard.service.DashboardService;
import com.pms.system.analytics.service.AnalyticsAuditService;

class AnalyticsControllerTest {

	@Test
	void rendersScopedAnalyticsForAuthenticatedUser() {
		DashboardService dashboardService = org.mockito.Mockito.mock(DashboardService.class);
		AnalyticsAuditService auditService = org.mockito.Mockito.mock(AnalyticsAuditService.class);
		AnalyticsController controller = new AnalyticsController(dashboardService, auditService);
		ExtendedModelMap model = new ExtendedModelMap();
		MockHttpServletRequest request = new MockHttpServletRequest();
		DashboardService.DashboardFilters filters = new DashboardService.DashboardFilters(2026L, "FIN", "Regular",
				"COMPLETED", 4L, LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"),
				"DISTRIBUTION", "LINE");
		when(dashboardService.getDashboardWithFilters("analyst", filters)).thenReturn(null);

		String view = controller.analytics(2026L, "FIN", "Regular", "COMPLETED", 4L,
				LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"), "DISTRIBUTION",
				"LINE", () -> "analyst", model, request);

		assertEquals("analytics/analytics", view);
		assertNotNull(model.getAttribute("generatedAt"));
		assertEquals("analyst", model.getAttribute("generatedBy"));
		verify(dashboardService).getDashboardWithFilters("analyst", filters);
		org.mockito.Mockito.verify(auditService).recordView("analyst", "Performance Analytics", filters, request);
	}

	@Test
	void rejectsUnauthenticatedAnalyticsAccess() {
		AnalyticsController controller = new AnalyticsController(org.mockito.Mockito.mock(DashboardService.class),
				org.mockito.Mockito.mock(AnalyticsAuditService.class));

		assertThrows(ResponseStatusException.class,
				() -> controller.analytics(null, null, null, null, null, null, null, null, null, null,
						new ExtendedModelMap(),
						new MockHttpServletRequest()));
	}
}
