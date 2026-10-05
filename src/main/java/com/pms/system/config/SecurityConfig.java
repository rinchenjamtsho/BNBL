package com.pms.system.config;

import java.util.Collections;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;

import com.pms.system.component.CustomAuthenticationFailureHandler;
import com.pms.system.user.service.UserService;

import jakarta.servlet.http.HttpServletResponse;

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
			CustomAuthenticationFailureHandler failureHandler) throws Exception {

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
						.requestMatchers("/", "/user/login", "/validateUser", "/css/**", "/images/**", "/js/**",
								"/webfonts/**", "/user/openregistrationfrm", "/user/saveuser", "/api/activate",
								"/user/request-password-reset", "/user/reset-password", "/user/forgot-password", "/error-page",
								"/bsc-perspectives/**", "/strategic-objectives/**", "/okrs/**", "/performance-cycles/**",
								"/goal-sheets/**", "/goals/**", "/key-results/**", "/performance-check-ins/**",
								"/feedback/**", "/appraisal-templates/**", "/performance-plans/**", "/performance-reviews/**",
								"/feedback-requests/**", "/dashboard/**", "/reports/**", "/analytics/**",
								"/notifications/**", "/notifications/settings", "/integration-logs/**", "/integration/status/**",
								"/audit-logs/**", "/audit/access-logs/**", "/audit/change-history/**",
								"/system-config/**", "/rating-scales/**", "/competencies/**", "/calibration/**", "/workflow-config/**")			
						.permitAll().anyRequest().authenticated())

				.formLogin(form -> form.loginPage("/user/login").loginProcessingUrl("/validateUser")
						// VERY IMPORTANT
						.usernameParameter("username").passwordParameter("password").failureHandler(failureHandler)
						.defaultSuccessUrl("/user/dashboard", true).permitAll())

				.logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/user/login?logout")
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
