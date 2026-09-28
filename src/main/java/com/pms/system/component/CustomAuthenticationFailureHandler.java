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


	@Override
	public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException exception) throws IOException, ServletException {

		String username = request.getParameter("username");

		log.warn("Login failed for user: {} | Reason: {}", username, exception.getClass().getSimpleName());

		// =====================================================
		// USER ALREADY TEMPORARILY BLOCKED
		// =====================================================

		if (loginAttemptService.isBlocked(username)) {

			log.warn("Login temporarily restricted for user: {}", username);

			response.sendRedirect(request.getContextPath() + "/login?locked=true");

			return;
		}

		// =====================================================
		// BAD USERNAME / PASSWORD
		// =====================================================

		if (exception instanceof BadCredentialsException) {

			boolean locked = loginAttemptService.loginFailed(username);

			if (locked) {

				log.warn("Maximum login attempts reached for user: {}", username);

				response.sendRedirect(request.getContextPath() + "/login?locked=true");

			} else {

				response.sendRedirect(request.getContextPath() + "/login?error=true");
			}

			return;
		}

		// =====================================================
		// DISABLED ACCOUNT
		// =====================================================

		if (exception instanceof DisabledException) {

			response.sendRedirect(request.getContextPath() + "/login?disabled=true");

			return;
		}

		// =====================================================
		// OTHER AUTHENTICATION ERRORS
		// =====================================================

		response.sendRedirect(request.getContextPath() + "/login?error=true");
	}

}
