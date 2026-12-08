package com.pms.system.reports.controller;

import java.security.Principal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.pms.system.dashboard.service.DashboardService;
import com.pms.system.dashboard.service.DashboardService.DashboardFilters;
import com.pms.system.analytics.service.AnalyticsAuditService;
import com.pms.system.reports.service.PmsReportService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/reports")
public class ReportsController {

	private final DashboardService dashboardService;
	private final AnalyticsAuditService analyticsAuditService;
	private final PmsReportService pmsReportService;

	@GetMapping
	public String reports(@RequestParam(required = false) Long cycleId,
			@RequestParam(required = false) String departmentCode,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) Long managerId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
			@RequestParam(required = false) String measure,
			Principal principal, Model model, HttpServletRequest request) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to view reports.");
		}
		DashboardFilters filters = new DashboardFilters(cycleId, departmentCode, category, status, managerId,
				fromDate, toDate, measure == null ? "AVERAGE" : measure);
		model.addAttribute("dashboard", dashboardService.getDashboardWithFilters(principal.getName(), filters));
		analyticsAuditService.recordView(principal.getName(), "Employee Performance Summary", filters, request);
		model.addAttribute("generatedAt", OffsetDateTime.now(ZoneId.of("Asia/Thimphu")));
		model.addAttribute("generatedBy", principal.getName());
		model.addAttribute("reportLinks", pmsReportService.getReportLinks());
		return "reports/reports";
	}
}
