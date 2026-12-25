package com.pms.system.config;

import java.util.List;
import java.util.Locale;
import java.util.Arrays;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.BeanCreationException;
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

	private static final String DELETE = "DELETE";

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http, AuthenticationManager authenticationManager,
			CustomAuthenticationFailureHandler failureHandler,
			CustomAuthenticationSuccessHandler successHandler,
			AuditLogService auditLogService,
			AuthorizationManager<RequestAuthorizationContext> roleMenuAuthorizationManager) {

		http.headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives("frame-ancestors 'self';"))
				.frameOptions(frame -> frame.sameOrigin())
				.addHeaderWriter((request, response) -> response.setHeader("Cross-Origin-Embedder-Policy", "unsafe-none"))
				.addHeaderWriter((request, response) -> response.setHeader("Cross-Origin-Resource-Policy", "same-origin"))
				.addHeaderWriter((request, response) -> response.setHeader("Permissions-Policy",
						"geolocation=(), camera=(), microphone=(), payment=(), usb=()")))

				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/api/integrations/erpnext/employees")
						.permitAll()
						.requestMatchers("/", "/user/login", "/validateUser", "/css/**", "/images/**", "/js/**",
								"/webfonts/**", "/vendor/**", "/api/activate",
								"/user/request-password-reset", "/user/reset-password", "/user/forgot-password",
								"/error-page", "/error")
						.permitAll()
						.requestMatchers("/dashboard", "/dashboard/**").authenticated()
						.anyRequest().access(roleMenuAuthorizationManager))

				.formLogin(form -> form.loginPage("/user/login").loginProcessingUrl("/validateUser")
						.usernameParameter("username").passwordParameter("password").failureHandler(failureHandler)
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

		try {
			return http.build();
		} catch (Exception e) {
			throw new BeanCreationException("securityFilterChain", "Unable to build the security filter chain.", e);
		}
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
		if (isReadMethod(method)) {
		    return List.of("VIEW");
		}
		if (DELETE.equals(method)) {
		    return List.of(DELETE);
		}
		if ("PUT".equals(method) || "PATCH".equals(method)) {
		    return List.of("EDIT");
		}
		String path = request.getRequestURI().toLowerCase(Locale.ROOT);
		if (path.contains("/delete")) {
		    return List.of(DELETE);
		}
		if (path.contains("/submit")) {
		    return List.of("SUBMIT");
		}
		if (containsAny(path, "/open", "/close")) {
		    return List.of("SUBMIT", "EDIT");
		}
		if (containsAny(path, "/approve", "/accept", "/reject")) {
		    return List.of("APPROVE");
		}
		if (path.contains("/archive")) {
		    return List.of("APPROVE");
		}
		if (path.endsWith("/active")) {
		    return List.of("EDIT");
		}
		if (containsAny(path, "/edit", "/update")) {
		    return List.of("EDIT");
		}
		if (path.contains("/nominations")) {
		    return List.of("EDIT");
		}
		return List.of("CREATE", "EDIT");
	}

	private boolean isReadMethod(String method) {
		return "GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method);
	}

	private boolean containsAny(String value, String... fragments) {
		return Arrays.stream(fragments).anyMatch(value::contains);
	}

	@Bean
	public AuthenticationManager authenticationManager(UserService userService, PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider authenticationProvider = new DaoAuthenticationProvider(userService);
		authenticationProvider.setPasswordEncoder(passwordEncoder);
		return new ProviderManager(List.of(authenticationProvider));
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
