package com.pms.system.analytics.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.dashboard.service.DashboardService.DashboardFilters;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

class AnalyticsAuditServiceTest {

	@Test
	void recordsReportViewsWithActorAndAppliedFilters() {
		AuditLogService auditLogService = mock(AuditLogService.class);
		UserRepository userRepository = mock(UserRepository.class);
		User user = new User();
		user.setId(42L);
		when(userRepository.findByUsername("analyst")).thenReturn(Optional.of(user));
		AnalyticsAuditService service = new AnalyticsAuditService(auditLogService, userRepository);
		DashboardFilters filters = new DashboardFilters(2026L, "FIN", "Regular", "COMPLETED", 7L,
				LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"));
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setRemoteAddr("192.0.2.10");
		request.addHeader("User-Agent", "analytics-test");

		service.recordView("analyst", "Performance Analytics", filters, request);

		ArgumentCaptor<AuditLogDTO> auditCaptor = ArgumentCaptor.forClass(AuditLogDTO.class);
		verify(auditLogService).createAuditLog(auditCaptor.capture());
		AuditLogDTO audit = auditCaptor.getValue();
		assertEquals(42L, audit.getUserId());
		assertEquals("analyst", audit.getUsername());
		assertEquals(AuditActionType.VIEWED, audit.getActionType());
		assertEquals(AuditEntityType.ANALYTICS_REPORT, audit.getEntityType());
		assertEquals(2026L, audit.getEntityId());
		assertEquals("192.0.2.10", audit.getIpAddress());
		assertEquals("analytics-test", audit.getUserAgent());
		assertTrue(audit.getDetails().contains("reportTitle=Performance Analytics"));
		assertTrue(audit.getDetails().contains("department=FIN"));
		assertTrue(audit.getDetails().contains("fromDate=2026-01-01"));
	}

	@Test
	void recordsExportFormatAndAppliedFilters() {
		AuditLogService auditLogService = mock(AuditLogService.class);
		UserRepository userRepository = mock(UserRepository.class);
		when(userRepository.findByUsername("analyst")).thenReturn(Optional.of(new User()));
		AnalyticsAuditService service = new AnalyticsAuditService(auditLogService, userRepository);
		DashboardFilters filters = new DashboardFilters(2026L, null, null, null, null, null, null);

		service.recordExport("analyst", "Performance Analytics Report", filters, "PDF",
				new MockHttpServletRequest());

		ArgumentCaptor<AuditLogDTO> auditCaptor = ArgumentCaptor.forClass(AuditLogDTO.class);
		verify(auditLogService).createAuditLog(auditCaptor.capture());
		assertEquals(AuditActionType.EXPORTED, auditCaptor.getValue().getActionType());
		assertEquals("PDF", auditCaptor.getValue().getNewValue());
		assertTrue(auditCaptor.getValue().getDetails().contains("activity=PDF"));
	}
}
