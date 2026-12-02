package com.pms.system.dashboard.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.pms.system.analytics.service.AnalyticsAuditService;
import com.pms.system.dashboard.service.DashboardService;

class DashboardControllerTest {

	private MockMvc mockMvc;
	private DashboardService dashboardService;
	private AnalyticsAuditService analyticsAuditService;

	@BeforeEach
	void setUp() {
		dashboardService = mock(DashboardService.class);
		analyticsAuditService = mock(AnalyticsAuditService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new DashboardController(dashboardService, analyticsAuditService))
				.build();
	}

	@Test
	void dashboardRouteResolvesToTheApplicationShell() throws Exception {
		mockMvc.perform(get("/dashboard"))
				.andExpect(status().isOk())
				.andExpect(view().name("layouts/dashboard"));
	}

	@Test
	void dashboardMenuContentUrlResolvesToDashboardTemplate() throws Exception {
		mockMvc.perform(get("/dashboard/content"))
				.andExpect(status().isOk())
				.andExpect(view().name("dashboard/dashboard"));
	}

	@Test
	void dashboardApiAppliesFiltersAndAuditsTheView() throws Exception {
		DashboardService.DashboardFilters filters = new DashboardService.DashboardFilters(2026L, "FIN", "Regular",
				"COMPLETED", 4L, LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"));
		MockHttpServletRequestBuilder request = get("/dashboard/api")
				.param("cycleId", "2026")
				.param("departmentCode", "FIN")
				.param("category", "Regular")
				.param("status", "COMPLETED")
				.param("managerId", "4")
				.param("fromDate", "2026-01-01")
				.param("toDate", "2026-12-31")
				.principal(() -> "analyst");
		when(dashboardService.getDashboardWithFilters("analyst", filters)).thenReturn(null);

		mockMvc.perform(request).andExpect(status().isOk());

		verify(dashboardService).getDashboardWithFilters("analyst", filters);
		org.mockito.Mockito.verify(analyticsAuditService)
				.recordView(org.mockito.ArgumentMatchers.eq("analyst"),
						org.mockito.ArgumentMatchers.eq("Performance Dashboard"),
						org.mockito.ArgumentMatchers.eq(filters), org.mockito.ArgumentMatchers.any());
	}
}
