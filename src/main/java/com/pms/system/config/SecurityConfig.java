package com.pms.system.config;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;

import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.component.CustomAuthenticationFailureHandler;
import com.pms.system.component.CustomAuthenticationSuccessHandler;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.user.service.UserService;

import jakarta.servlet.http.HttpServletResponse;
import java.util.UUID;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	// constructor to init

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http, AuthenticationManager authenticationManager,
			CustomAuthenticationFailureHandler failureHandler,
			CustomAuthenticationSuccessHandler successHandler,
			AuditLogService auditLogService,
			AuthorizationManager<RequestAuthorizationContext> roleMenuAuthorizationManager) throws Exception {

		http.headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives("frame-ancestors 'self';"))
				.frameOptions(frame -> frame.sameOrigin()).addHeaderWriter((request, response) -> {
					response.setHeader("Cross-Origin-Embedder-Policy", "unsafe-none");
				})

				.addHeaderWriter((request, response) -> {
					response.setHeader("Cross-Origin-Resource-Policy", "same-origin");
				}).addHeaderWriter((request, response) -> {
					response.setHeader("Permissions-Policy",
							"geolocation=(), camera=(), microphone=(), payment=(), usb=()");
				}))

				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/api/integrations/erpnext/employees")
						.permitAll()
						.requestMatchers("/", "/user/login", "/validateUser", "/css/**", "/images/**", "/js/**",
								"/webfonts/**", "/api/activate",
								"/user/request-password-reset", "/user/reset-password", "/user/forgot-password",
								"/error-page", "/error")
						.permitAll()
						.requestMatchers("/dashboard", "/dashboard/**").authenticated()
						.anyRequest().access(roleMenuAuthorizationManager))

				.formLogin(form -> form.loginPage("/user/login").loginProcessingUrl("/validateUser")
						// VERY IMPORTANT
						.usernameParameter("username").passwordParameter("password").failureHandler(failureHandler)
						// the success handler redirects to /dashboard; do not add defaultSuccessUrl
						// here, it would replace the custom success handler
						.successHandler(successHandler).permitAll())

				.logout(logout -> logout.logoutUrl("/logout").logoutSuccessHandler((request, response, authentication) -> {
							if (authentication != null) {
								auditLogService.createAuditLog(AuditLogDTO.builder()
										.logCode("AUD-" + UUID.randomUUID().toString().replace("-", "")
												.substring(0, 16).toUpperCase())
										.username(authentication.getName())
										.actionType(AuditActionType.LOGGED_OUT)
										.entityType(AuditEntityType.USER)
										.ipAddress(request.getRemoteAddr())
										.userAgent(request.getHeader("User-Agent"))
										.details("User logged out.")
										.build());
							}
							response.sendRedirect(request.getContextPath() + "/user/login?logout");
						})
						.invalidateHttpSession(true).clearAuthentication(true).deleteCookies("JSESSIONID"))

				.sessionManagement(session -> session.invalidSessionUrl("/user/login?expired=true").maximumSessions(1)
						.expiredSessionStrategy(sessionExpiredStrategy()))

				.authenticationManager(authenticationManager);

		return http.build();
	}

	@Bean
	public AuthorizationManager<RequestAuthorizationContext> roleMenuAuthorizationManager(
		    RoleMenuPermissionService roleMenuPermissionService) {
		return (authenticationSupplier, context) -> {
		    Authentication authentication = authenticationSupplier.get();
		    if (authentication == null || !authentication.isAuthenticated()
		            || authentication instanceof AnonymousAuthenticationToken) {
		        return new AuthorizationDecision(false);
		    }
		    HttpServletRequest request = context.getRequest();
		    String requestPath = request.getRequestURI().substring(request.getContextPath().length());
		    if (!roleMenuPermissionService.hasMenu(requestPath)) {
		        return new AuthorizationDecision(false);
		    }
		    return new AuthorizationDecision(requiredMenuPermissions(request).stream()
		            .anyMatch(permission -> roleMenuPermissionService.hasPermission(
		                    authentication.getName(), requestPath, permission)));
		};
	}

	private List<String> requiredMenuPermissions(HttpServletRequest request) {
		String method = request.getMethod().toUpperCase(Locale.ROOT);
		if ("GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method)) {
		    return List.of("VIEW");
		}
		if ("DELETE".equals(method)) {
		    return List.of("DELETE");
		}
		if ("PUT".equals(method) || "PATCH".equals(method)) {
		    return List.of("EDIT");
		}
		String path = request.getRequestURI().toLowerCase(Locale.ROOT);
		if (path.contains("/delete")) {
		    return List.of("DELETE");
		}
		if (path.contains("/submit")) {
		    return List.of("SUBMIT");
		}
		if (path.contains("/open") || path.contains("/close")) {
		    return List.of("SUBMIT", "EDIT");
		}
		if (path.contains("/approve") || path.contains("/accept") || path.contains("/reject")) {
		    return List.of("APPROVE");
		}
		if (path.contains("/archive")) {
		    return List.of("APPROVE");
		}
		if (path.endsWith("/active")) {
		    return List.of("EDIT");
		}
		if (path.contains("/edit") || path.contains("/update")) {
		    return List.of("EDIT");
		}
		if (path.contains("/nominations")) {
		    return List.of("EDIT");
		}
		return List.of("CREATE", "EDIT");
	}

	@Bean
	public DaoAuthenticationProvider authenticationProvider(UserService userService, PasswordEncoder passwordEncoder) {

		DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userService); // ✅ constructor injection

		authProvider.setPasswordEncoder(passwordEncoder);

		return authProvider;
	}

	@Bean
	public AuthenticationManager authenticationManager(DaoAuthenticationProvider daoAuthenticationProvider) {
		return new ProviderManager(Collections.singletonList(daoAuthenticationProvider));
	}

	@Bean
	public SessionInformationExpiredStrategy sessionExpiredStrategy() {
		return event -> {
			HttpServletResponse response = event.getResponse();
			response.setContentType("text/html");

			response.getWriter().write("<script>window.top.location='/user/login?expired=true'</script>");
		};
	}
}
