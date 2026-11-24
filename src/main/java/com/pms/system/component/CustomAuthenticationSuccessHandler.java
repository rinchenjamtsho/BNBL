package com.pms.system.component;

import java.io.IOException;
import java.util.Collection;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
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

		Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();

		if (authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_STUDENT"))) {

			response.sendRedirect("/dashboard");

		} else {

			response.sendRedirect("/dashboard");
		}
	}

}
