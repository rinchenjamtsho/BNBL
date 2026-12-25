package com.pms.system.audit.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/audit-logs")
@Slf4j
public class AuditLogController {

	private final AuditLogService auditLogService;

	private static final String DISPLAY_LOG_LIST = "audit/audit-log-list";

	@GetMapping
	public String index() {
		return "redirect:/audit-logs/all";
	}

	@GetMapping("/all")
	public String showAllAuditLogs(Model model) {
		log.info("Show all audit logs");
		List<AuditLogDTO> logs = auditLogService.getAllAuditLogs();
		model.addAttribute("logs", logs);
		return DISPLAY_LOG_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editAuditLog(@PathVariable Long id, Model model) {
		AuditLogDTO log = auditLogService.getAuditLogById(id);
		model.addAttribute("log", log);
		return DISPLAY_LOG_LIST;
	}

	@GetMapping("/code/{logCode}")
	public ResponseEntity<AuditLogDTO> getAuditLogByCode(@PathVariable String logCode) {
		return ResponseEntity.ok(auditLogService.getAuditLogByCode(logCode));
	}

	@GetMapping("/user/{userId}")
	public ResponseEntity<List<AuditLogDTO>> getByUserId(@PathVariable Long userId) {
		return ResponseEntity.ok(auditLogService.getByUserId(userId));
	}

	@GetMapping("/username/{username}")
	public ResponseEntity<List<AuditLogDTO>> getByUsername(@PathVariable String username) {
		return ResponseEntity.ok(auditLogService.getByUsername(username));
	}

	@GetMapping("/entity/{entityType}")
	public ResponseEntity<List<AuditLogDTO>> getByEntityType(@PathVariable AuditEntityType entityType) {
		return ResponseEntity.ok(auditLogService.getByEntityType(entityType));
	}

	@GetMapping("/entity/{entityType}/{entityId}")
	public ResponseEntity<List<AuditLogDTO>> getByEntityTypeAndEntityId(@PathVariable AuditEntityType entityType,
			@PathVariable Long entityId) {
		return ResponseEntity.ok(auditLogService.getByEntityTypeAndEntityId(entityType, entityId));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteAuditLog(@PathVariable Long id) {
		log.warn("Rejected attempt to delete immutable audit log ID: {}", id);
		return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
	}
}
