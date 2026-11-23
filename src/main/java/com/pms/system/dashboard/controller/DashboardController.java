package com.pms.system.dashboard.controller;

import java.security.Principal;
import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.analytics.service.AnalyticsAuditService;
import com.pms.system.dashboard.service.DashboardService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/dashboard")
public class DashboardController {

	private final DashboardService dashboardService;
	private final AnalyticsAuditService analyticsAuditService;

	@GetMapping
	public String dashboard() {
		return "layouts/dashboard";
	}

	@GetMapping("/content")
	public String dashboardContent() {
		return "dashboard/dashboard";
	}

	@GetMapping("/api")
	@ResponseBody
	public DashboardService.DashboardData dashboardData(
			@RequestParam(required = false) Long cycleId,
			@RequestParam(required = false) String departmentCode,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) Long managerId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
			Principal principal, HttpServletRequest request) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to view the dashboard.");
		}
		DashboardService.DashboardFilters filters = new DashboardService.DashboardFilters(
				cycleId, departmentCode, category, status, managerId, fromDate, toDate);
		DashboardService.DashboardData data = dashboardService.getDashboardWithFilters(principal.getName(), filters);
		analyticsAuditService.recordView(principal.getName(), "Performance Dashboard", filters, request);
		return data;
	}

	@GetMapping("/admin")
	public String adminDashboardRedirect() {
		return "redirect:/dashboard";
	}
}
