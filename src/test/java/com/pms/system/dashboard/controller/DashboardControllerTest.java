package com.pms.system.dashboard.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.pms.system.dashboard.service.DashboardService;

class DashboardControllerTest {

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(
				new DashboardController(mock(DashboardService.class))).build();
	}

	@Test
	void dashboardMenuContentUrlResolvesToDashboardTemplate() throws Exception {
		mockMvc.perform(get("/dashboard/content"))
				.andExpect(status().isOk())
				.andExpect(view().name("dashboard/dashboard"));
	}
}
