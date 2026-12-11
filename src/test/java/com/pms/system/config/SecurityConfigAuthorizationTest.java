package com.pms.system.config;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigAuthorizationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void goalSheetsRequireAuthentication() throws Exception {
		mockMvc.perform(get("/goal-sheets"))
				.andExpect(status().is3xxRedirection())
				.andExpect(header().string("Location", containsString("/user/login")));
	}

	@Test
	void reportsRequireAuthentication() throws Exception {
		mockMvc.perform(get("/reports"))
				.andExpect(status().is3xxRedirection())
				.andExpect(header().string("Location", containsString("/user/login")));
	}

	@Test
	void authenticatedUserCanOpenDashboardWithoutMenuPermission() throws Exception {
		mockMvc.perform(get("/dashboard").with(user("employee").roles("EMPLOYEE")))
				.andExpect(status().isOk());
	}

	@Test
	void employeeCannotOpenRolePermissionConfiguration() throws Exception {
		mockMvc.perform(get("/rmp/permission-config-form").with(user("employee").roles("EMPLOYEE")))
				.andExpect(status().isForbidden());
	}

	@Test
	void employeeCannotOpenExecutiveGoalSheetSetterConfiguration() throws Exception {
		mockMvc.perform(get("/executive-goal-sheet-setters").with(user("employee").roles("EMPLOYEE")))
				.andExpect(status().isForbidden());
	}

	@Test
	void employeeCannotOpenUserProvisioning() throws Exception {
		mockMvc.perform(get("/user/registration-form").with(user("employee").roles("EMPLOYEE")))
				.andExpect(status().isForbidden());
	}

	@Test
	void erpEndpointIsPublicToSecurityButRequiresConfiguredIntegrationCredential() throws Exception {
		mockMvc.perform(post("/api/integrations/erpnext/employees").with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"eventId":"evt-test","eventType":"UPDATE","sourceChangedAt":"2026-01-02T00:00:00",
						"employeeCode":"E-1","employeeName":"Employee One","employeeStatus":"In Service"}
						"""))
				.andExpect(status().isServiceUnavailable());
	}

}
