package com.pms.system.audit.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;

class AccessLogsControllerTest {

	@Test
	void includesSensitiveEmployeeProfileAccessAlongsideAuthenticationEvents() {
		AuditLogService auditLogService = mock(AuditLogService.class);
		AuditLogDTO employeeAccess = AuditLogDTO.builder()
				.actionType(AuditActionType.VIEWED)
				.entityType(AuditEntityType.EMPLOYEE)
				.build();
		AuditLogDTO employeeExport = AuditLogDTO.builder()
				.actionType(AuditActionType.EXPORTED)
				.entityType(AuditEntityType.EMPLOYEE)
				.build();
		AuditLogDTO unrelatedView = AuditLogDTO.builder()
				.actionType(AuditActionType.VIEWED)
				.entityType(AuditEntityType.GOAL)
				.build();
		AuditLogDTO login = AuditLogDTO.builder()
				.actionType(AuditActionType.LOGIN_SUCCEEDED)
				.build();
		when(auditLogService.getAllAuditLogs())
				.thenReturn(List.of(employeeAccess, employeeExport, unrelatedView, login));

		ExtendedModelMap model = new ExtendedModelMap();
		new AccessLogsController(auditLogService).accessLogs(model);

		assertEquals(List.of(employeeAccess, employeeExport, login), model.getAttribute("logs"));
	}
}
