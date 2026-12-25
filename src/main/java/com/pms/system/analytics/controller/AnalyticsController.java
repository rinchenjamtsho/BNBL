package com.pms.system.analytics.controller;

import java.security.Principal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.format.annotation.DateTimeFormat;

import com.pms.system.dashboard.service.DashboardService;
import com.pms.system.dashboard.service.DashboardService.DashboardFilters;
import com.pms.system.analytics.service.AnalyticsAuditService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/analytics")
public class AnalyticsController {

	private final DashboardService dashboardService;
	private final AnalyticsAuditService analyticsAuditService;

	@GetMapping
	public String analytics(@RequestParam(required = false) Long cycleId,
			@RequestParam(required = false) String departmentCode,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) Long managerId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
			@RequestParam(required = false) String measure,
			@RequestParam(required = false) String view,
			Principal principal, Model model, HttpServletRequest request) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to view analytics.");
		}
		DashboardFilters filters = new DashboardFilters(cycleId, departmentCode, category, status, managerId,
				fromDate, toDate, measure,
				view == null ? "TABLE" : view);
		var dashboard = dashboardService.getDashboardWithFilters(principal.getName(), filters);
		model.addAttribute("dashboard", dashboard);
		if (dashboard != null) {
			filters = dashboard.filters();
		}
		analyticsAuditService.recordView(principal.getName(), "Performance Analytics", filters, request);
		model.addAttribute("generatedAt", OffsetDateTime.now(ZoneId.of("Asia/Thimphu")));
		model.addAttribute("generatedBy", principal.getName());
		return "analytics/analytics";
	}
}
