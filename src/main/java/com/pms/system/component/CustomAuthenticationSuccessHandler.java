package com.pms.system.component;

import java.io.IOException;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import com.pms.system.user.service.LoginAttemptService;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;


@Component
@RequiredArgsConstructor
public class CustomAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

	public static final String LOGIN_SUCCESS_SESSION_KEY = "LOGIN_SUCCESS_USER";

	private final AuditLogService auditLogService;
	private final LoginAttemptService loginAttemptService;

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication authentication) throws IOException, ServletException {
			loginAttemptService.loginSucceeded(authentication.getName());
		auditLogService.createAuditLog(AuditLogDTO.builder()
				.logCode("AUD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase())
				.username(authentication.getName())
				.actionType(AuditActionType.LOGIN_SUCCEEDED)
				.entityType(AuditEntityType.USER)
				.ipAddress(request.getRemoteAddr())
				.userAgent(request.getHeader("User-Agent"))
				.details("Authentication succeeded.")
				.build());

		// one-time flag: the dashboard shows the welcome bar once, then clears it
		request.getSession().setAttribute(LOGIN_SUCCESS_SESSION_KEY, authentication.getName());

		response.sendRedirect(request.getContextPath() + "/dashboard");
	}

}
