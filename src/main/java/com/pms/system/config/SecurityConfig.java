package com.pms.system.config;

import java.util.Collections;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;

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
			AuditLogService auditLogService) throws Exception {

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
						.requestMatchers(HttpMethod.POST, "/organization-chart/assignments",
								"/organization-chart/assignments/**")
						.hasAnyRole("ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR")
						.requestMatchers("/goal-sheet-permissions/**")
						.hasAnyRole("ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR")
						.requestMatchers("/rmp/**", "/user/registration-form", "/user/save", "/user/listusers",
								"/user/edit/**")
						.hasAnyRole("ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR")
						.requestMatchers("/designation-groupings/**")
						.hasAnyRole("ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR")
						.requestMatchers("/system-config/executive-weights/**")
						.hasAnyRole("ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR")
						.requestMatchers(HttpMethod.PUT, "/feedback/**", "/feedback-requests/**")
						.hasAnyRole("ADMIN", "APPROVER", "HR_ADMIN", "HR_ADMINISTRATOR")
						.requestMatchers(HttpMethod.DELETE, "/feedback/**", "/feedback-requests/**")
						.hasAnyRole("ADMIN", "APPROVER", "HR_ADMIN", "HR_ADMINISTRATOR")
						.requestMatchers(HttpMethod.PATCH, "/feedback-requests/**")
						.hasAnyRole("ADMIN", "APPROVER", "HR_ADMIN", "HR_ADMINISTRATOR")
						.requestMatchers("/feedback-requests/questions/**")
						.hasAnyRole("ADMIN", "APPROVER", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR",
								"360_QUESTIONNAIRE_EDITOR")
						.requestMatchers("/feedback-requests/360-results/**", "/feedback-requests/360-nominations/**",
								"/feedback-requests/annual-360/**")
						.hasAnyRole("ADMIN", "APPROVER", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR")
						.requestMatchers("/feedback/all").hasAnyRole("ADMIN", "APPROVER", "HR_ADMIN", "HR_ADMINISTRATOR")
						.requestMatchers("/feedback/edit/**", "/feedback/code/**", "/feedback/employee/**",
								"/feedback/reviewer/**", "/feedback/goal-sheet/**", "/feedback/goal/**", "/feedback/type/**",
								"/feedback/source/**", "/feedback/unacknowledged/**", "/feedback-requests/all",
								"/feedback-requests/edit/**", "/feedback-requests/code/**", "/feedback-requests/employee/**",
								"/feedback-requests/type/**", "/feedback-requests/status/**")
						.hasAnyRole("ADMIN", "APPROVER", "HR_ADMIN", "HR_ADMINISTRATOR")
						.requestMatchers("/appraisal-templates", "/appraisal-templates/**")
						.hasAnyRole("ADMIN", "APPROVER", "HR_ADMIN", "HR_ADMINISTRATOR")
						.requestMatchers("/admin/**", "/appraisal-templates", "/appraisal-templates/**",
								"/calibration/**", "/workflow-config/**",
								"/system-config/**", "/notifications/settings", "/notifications/settings/**",
								"/notifications/deliveries", "/notifications/deliveries/**",
								"/notifications/all", "/notifications/form",
								"/notifications/edit/**", "/notifications/type/**", "/notifications/priority/**",
								"/audit-logs/**", "/audit/access-logs/**",
								"/audit/change-history/**", "/integration-logs/**", "/integration/status/**")
						.hasAnyRole("ADMIN", "APPROVER", "HR_ADMIN", "HR_ADMINISTRATOR")
						.requestMatchers("/feedback/my", "/feedback/request/**", "/performance-reviews/**",
								"/notifications/my", "/notifications/my/**", "/notifications/employee/**",
								"/notifications/unread/**").authenticated()
						.requestMatchers("/dashboard", "/dashboard/**").authenticated()
						.requestMatchers("/api/integrations/erpnext/employees")
						.permitAll()
						.requestMatchers("/", "/user/login", "/validateUser", "/css/**", "/images/**", "/js/**",
								"/webfonts/**", "/api/activate",
								"/user/request-password-reset", "/user/reset-password", "/user/forgot-password",
								"/error-page")
						.permitAll().anyRequest().authenticated())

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
