package com.pms.system.analytics.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.dashboard.service.DashboardService.DashboardFilters;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.user.repository.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AnalyticsAuditService {

	private final AuditLogService auditLogService;
	private final UserRepository userRepository;

	public void recordView(String username, String reportTitle, DashboardFilters filters,
			HttpServletRequest request) {
		recordActivity(username, reportTitle, filters, request, AuditActionType.VIEWED, "VIEW");
	}

	public void recordExport(String username, String reportTitle, DashboardFilters filters, String format,
			HttpServletRequest request) {
		recordActivity(username, reportTitle, filters, request, AuditActionType.EXPORTED, format);
	}

	private void recordActivity(String username, String reportTitle, DashboardFilters filters,
			HttpServletRequest request, AuditActionType actionType, String activity) {
		auditLogService.createAuditLog(AuditLogDTO.builder()
				.logCode("AR" + UUID.randomUUID().toString().replace("-", "").substring(0, 28))
				.userId(userRepository.findByUsername(username).map(user -> user.getId()).orElse(null))
				.username(username)
				.actionType(actionType)
				.entityType(AuditEntityType.ANALYTICS_REPORT)
				.entityId(filters.cycleId())
				.newValue(activity)
				.ipAddress(limit(request.getRemoteAddr(), 50))
				.userAgent(limit(request.getHeader("User-Agent"), 500))
				.details("reportTitle=" + reportTitle + "; activity=" + activity
						+ "; appliedFilters=" + describe(filters))
				.build());
	}

	private String describe(DashboardFilters filters) {
		return "cycle=" + value(filters.cycleId())
				+ ", department=" + value(filters.departmentCode())
				+ ", category=" + value(filters.category())
				+ ", status=" + value(filters.status())
				+ ", manager=" + value(filters.managerId())
				+ ", fromDate=" + value(filters.fromDate())
				+ ", toDate=" + value(filters.toDate())
				+ ", measure=" + value(filters.measure() == null ? "AVERAGE" : filters.measure())
				+ ", view=" + value(filters.view() == null ? "TABLE" : filters.view());
	}

	private String value(Object value) {
		return value == null ? "all" : value.toString();
	}

	private String limit(String value, int maxLength) {
		return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
	}
}
