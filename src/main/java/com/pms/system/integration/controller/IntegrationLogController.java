package com.pms.system.integration.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import com.pms.system.integration.service.IntegrationLogService;
import com.pms.system.pms.dto.IntegrationLogDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/integration-logs")
public class IntegrationLogController {

	private final IntegrationLogService integrationLogService;

	private static String DISPLAY_LOG_LIST = "integration/integration-log-list";

	@GetMapping
	public String index() {
		return "redirect:/integration-logs/all";
	}

	@GetMapping("/all")
	public String showAllIntegrationLogs(Model model) {
		log.info("Show all integration logs");
		List<IntegrationLogDTO> logs = integrationLogService.getAllIntegrationLogs();
		model.addAttribute("logs", logs);
		return DISPLAY_LOG_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editIntegrationLog(@PathVariable Long id, Model model) {
		IntegrationLogDTO log = integrationLogService.getIntegrationLogById(id);
		model.addAttribute("log", log);
		return DISPLAY_LOG_LIST;
	}

	@GetMapping("/code/{logCode}")
	public ResponseEntity<IntegrationLogDTO> getIntegrationLogByCode(@PathVariable String logCode) {
		return ResponseEntity.ok(integrationLogService.getIntegrationLogByCode(logCode));
	}

	@GetMapping("/type/{integrationType}")
	public ResponseEntity<List<IntegrationLogDTO>> getByIntegrationType(@PathVariable String integrationType) {
		return ResponseEntity.ok(integrationLogService.getByIntegrationType(integrationType));
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<List<IntegrationLogDTO>> getByStatus(@PathVariable String status) {
		return ResponseEntity.ok(integrationLogService.getByStatus(status));
	}

	@GetMapping("/entity/{entityType}")
	public ResponseEntity<List<IntegrationLogDTO>> getByEntityType(@PathVariable String entityType) {
		return ResponseEntity.ok(integrationLogService.getByEntityType(entityType));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteIntegrationLog(@PathVariable Long id) {
		log.info("Request to delete integration log ID: {}", id);
		integrationLogService.deleteIntegrationLog(id);
		return ResponseEntity.noContent().build();
	}
}
