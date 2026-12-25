package com.pms.system.analytics.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import com.lowagie.text.DocumentException;
import com.pms.system.analytics.service.AnalyticsAuditService;
import com.pms.system.analytics.service.AnalyticsExportService;
import com.pms.system.dashboard.service.DashboardService;
import com.pms.system.dashboard.service.DashboardService.DashboardData;
import com.pms.system.dashboard.service.DashboardService.DashboardFilters;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/analytics")
@Slf4j
public class AnalyticsExportController {

	private static final String REPORT_TITLE = "Performance Analytics Report";
	private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Thimphu");
	private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX");

	private final DashboardService dashboardService;
	private final AnalyticsAuditService analyticsAuditService;
	private final AnalyticsExportService analyticsExportService;

	@GetMapping("/export.xlsx")
	public ResponseEntity<byte[]> exportExcel(@RequestParam(required = false) Long cycleId,
			@RequestParam(required = false) String departmentCode,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) Long managerId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
			@RequestParam(required = false) String measure,
			@RequestParam(required = false) String view,
			Principal principal, HttpServletRequest request) {
		DashboardFilters filters = new DashboardFilters(cycleId, departmentCode, category, status, managerId,
				fromDate, toDate, measure, view);
		return export(filters, principal, request, ExportFormat.EXCEL);
	}

	@GetMapping("/export.pdf")
	public ResponseEntity<byte[]> exportPdf(@RequestParam(required = false) Long cycleId,
			@RequestParam(required = false) String departmentCode,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) Long managerId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
			@RequestParam(required = false) String measure,
			@RequestParam(required = false) String view,
			Principal principal, HttpServletRequest request) {
		DashboardFilters filters = new DashboardFilters(cycleId, departmentCode, category, status, managerId,
				fromDate, toDate, measure, view);
		return export(filters, principal, request, ExportFormat.PDF);
	}

	@GetMapping("/export.docx")
	public ResponseEntity<byte[]> exportWord(@RequestParam(required = false) Long cycleId,
			@RequestParam(required = false) String departmentCode,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) Long managerId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
			@RequestParam(required = false) String measure,
			@RequestParam(required = false) String view,
			Principal principal, HttpServletRequest request) {
		DashboardFilters filters = new DashboardFilters(cycleId, departmentCode, category, status, managerId,
				fromDate, toDate, measure, view);
		return export(filters, principal, request, ExportFormat.WORD);
	}

	private ResponseEntity<byte[]> export(DashboardFilters filters, Principal principal,
			HttpServletRequest request, ExportFormat format) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to export analytics.");
		}
		DashboardFilters effectiveFilters = filters.view() == null
				? new DashboardFilters(filters.cycleId(), filters.departmentCode(), filters.category(),
						filters.status(), filters.managerId(), filters.fromDate(), filters.toDate(),
						filters.measure(), "TABLE")
				: filters;
		DashboardData dashboard = dashboardService.getDashboardWithFilters(principal.getName(), effectiveFilters);
		String generatedAt = OffsetDateTime.now(BUSINESS_TIME_ZONE).format(TIMESTAMP_FORMAT)
				+ " (Asia/Thimphu)";
		AnalyticsExportService.ReportData report = new AnalyticsExportService.ReportData(REPORT_TITLE, generatedAt,
				principal.getName(), describe(dashboard.filters()), dashboard);
		byte[] file;
		try {
			file = switch (format) {
				case EXCEL -> analyticsExportService.createExcel(report);
				case PDF -> analyticsExportService.createPdf(report);
				case WORD -> analyticsExportService.createWord(report);
			};
		} catch (IOException | DocumentException e) {
			log.error("Unable to generate analytics {} export for {}", format.name(), principal.getName(), e);
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Unable to generate the analytics export.", e);
		}
		analyticsAuditService.recordExport(principal.getName(), REPORT_TITLE, dashboard.filters(), format.name(),
				request);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(format.contentType))
				.header(HttpHeaders.CONTENT_DISPOSITION,
						org.springframework.http.ContentDisposition.attachment()
								.filename("performance-analytics-report." + format.extension, StandardCharsets.UTF_8)
								.build().toString())
				.body(file);
	}

	private String describe(DashboardFilters filters) {
		return "Cycle=" + value(filters.cycleId())
				+ "; Department=" + value(filters.departmentCode())
				+ "; Category=" + value(filters.category())
				+ "; Status=" + value(filters.status())
				+ "; Manager=" + value(filters.managerId())
				+ "; From=" + value(filters.fromDate())
				+ "; To=" + value(filters.toDate())
				+ "; Measure=" + value(filters.measure())
				+ "; View=" + value(filters.view());
	}

	private String value(Object value) {
		return value == null ? "All" : value.toString();
	}

	private enum ExportFormat {
		EXCEL("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
		PDF("pdf", MediaType.APPLICATION_PDF_VALUE),
		WORD("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

		private final String extension;
		private final String contentType;

		ExportFormat(String extension, String contentType) {
			this.extension = extension;
			this.contentType = contentType;
		}
	}
}
