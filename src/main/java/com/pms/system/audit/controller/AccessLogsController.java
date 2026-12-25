package com.pms.system.audit.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;

import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/audit/access-logs")
@RequiredArgsConstructor
public class AccessLogsController {

	private final AuditLogService auditLogService;

	@GetMapping
	public String accessLogs(Model model) {
		model.addAttribute("logs", auditLogService.getAllAuditLogs().stream()
				.filter(log -> log.getActionType() == AuditActionType.LOGIN_SUCCEEDED
						|| log.getActionType() == AuditActionType.LOGIN_FAILED
						|| log.getActionType() == AuditActionType.LOGGED_OUT
						|| log.getActionType() == AuditActionType.PASSWORD_CHANGED
						|| log.getActionType() == AuditActionType.MFA_CHANGED
						|| log.getEntityType() == AuditEntityType.EMPLOYEE
								&& (log.getActionType() == AuditActionType.VIEWED
										|| log.getActionType() == AuditActionType.EXPORTED))
				.toList());
		return "audit/access-logs";
	}
}
