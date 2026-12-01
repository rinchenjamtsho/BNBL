package com.pms.system.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.user.service.LoginAttemptService;

class CustomAuthenticationSuccessHandlerTest {

	@Test
	void redirectsSuccessfulLoginToDashboardShell() throws Exception {
		CustomAuthenticationSuccessHandler handler = new CustomAuthenticationSuccessHandler(
				mock(AuditLogService.class), mock(LoginAttemptService.class));
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpServletResponse response = new MockHttpServletResponse();
		var authentication = new UsernamePasswordAuthenticationToken("user", "password",
				List.of(new SimpleGrantedAuthority("ROLE_USER")));

		handler.onAuthenticationSuccess(request, response, authentication);

		assertEquals("/dashboard", response.getRedirectedUrl());
	}
}
