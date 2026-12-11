package com.pms.system.component;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import com.pms.system.user.service.LoginAttemptService;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;
import java.util.UUID;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;


//using the lombok feature
//created on 15092026

@Component
@RequiredArgsConstructor 
@Slf4j
public class CustomAuthenticationFailureHandler implements AuthenticationFailureHandler{

	//call the Repo and Service
	private final LoginAttemptService loginAttemptService;
	private final AuditLogService auditLogService;


	@Override
	public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException exception) throws IOException, ServletException {

		String username = request.getParameter("username");

		log.warn("Login failed for user: {} | Reason: {}", username, exception.getClass().getSimpleName());
		auditLogService.createAuditLog(AuditLogDTO.builder()
				.logCode("AUD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase())
				.username(username)
				.actionType(AuditActionType.LOGIN_FAILED)
				.entityType(AuditEntityType.USER)
				.ipAddress(request.getRemoteAddr())
				.userAgent(request.getHeader("User-Agent"))
				.details("Authentication failed: " + exception.getClass().getSimpleName())
				.build());

		// =====================================================
		// USER ALREADY TEMPORARILY BLOCKED
		// =====================================================

		if (loginAttemptService.isBlocked(username)) {

			log.warn("Login temporarily restricted for user: {}", username);

			response.sendRedirect(request.getContextPath() + "/user/login?locked=true");

			return;
		}

		// =====================================================
		// BAD USERNAME / PASSWORD
		// =====================================================

		if (exception instanceof BadCredentialsException) {

			boolean locked = loginAttemptService.loginFailed(username);

			if (locked) {

				log.warn("Maximum login attempts reached for user: {}", username);

				response.sendRedirect(request.getContextPath() + "/user/login?locked=true");

			} else {

				response.sendRedirect(request.getContextPath() + "/user/login?error=true");
			}

			return;
		}

		// =====================================================
		// DISABLED ACCOUNT
		// =====================================================

		if (exception instanceof DisabledException) {

			response.sendRedirect(request.getContextPath() + "/user/login?disabled=true");

			return;
		}

		// =====================================================
		// OTHER AUTHENTICATION ERRORS
		// =====================================================

		response.sendRedirect(request.getContextPath() + "/user/login?error=true");
	}

}
