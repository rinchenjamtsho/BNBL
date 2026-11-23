package com.pms.system.audit.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;

import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/audit/change-history")
@RequiredArgsConstructor
public class ChangeHistoryController {

	private final AuditLogService auditLogService;

	@GetMapping
	public String changeHistory(Model model) {
		model.addAttribute("logs", auditLogService.getAllAuditLogs().stream()
				.filter(log -> log.getActionType() == AuditActionType.CREATED
						|| log.getActionType() == AuditActionType.UPDATED
						|| log.getActionType() == AuditActionType.SUBMITTED
						|| log.getActionType() == AuditActionType.APPROVED
						|| log.getActionType() == AuditActionType.REJECTED
						|| log.getActionType() == AuditActionType.RETURNED
						|| log.getActionType() == AuditActionType.CALIBRATED
						|| log.getActionType() == AuditActionType.COMPLETED
						|| log.getActionType() == AuditActionType.CANCELLED)
				.toList());
		return "audit/change-history";
	}
}
