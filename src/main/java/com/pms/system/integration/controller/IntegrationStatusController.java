package com.pms.system.integration.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/integration/status")
public class IntegrationStatusController {

	@GetMapping
	public String status() {
		return "integration/integration-status";
	}
}
