package com.pms.system.dashboard.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.dashboard.service.DashboardService;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/dashboard")
public class DashboardController {

	private final DashboardService dashboardService;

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
			@RequestParam(required = false) Long cycleId, Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to view the dashboard.");
		}
		return dashboardService.getDashboard(principal.getName(), cycleId);
	}

	@GetMapping("/admin")
	public String adminDashboardRedirect() {
		return "redirect:/dashboard";
	}
}
