package com.pms.system.reports.controller;

import java.security.Principal;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.lowagie.text.DocumentException;
import com.pms.system.reports.service.PmsReportExportService;
import com.pms.system.reports.service.PmsReportService;
import com.pms.system.reports.service.PmsReportService.ReportData;
import com.pms.system.reports.service.PmsReportService.ReportFilters;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/reports")
public class PmsReportController {

	private final PmsReportService reportService;
	private final PmsReportExportService exportService;

	@GetMapping("/{code}")
	public String report(@PathVariable String code, @ModelAttribute ReportFilters filters,
			Principal principal, Model model) {
		String username = requirePrincipal(principal);
		ReportData report = reportService.generate(code, filters, username);
		model.addAttribute("report", report);
		model.addAttribute("filters", filters);
		model.addAttribute("options", reportService.getOptions(username));
		model.addAttribute("reportLinks", reportService.getReportLinks());
		model.addAttribute("generatedAt", OffsetDateTime.now(ZoneId.of("Asia/Thimphu")));
		model.addAttribute("generatedBy", username);
		return "reports/" + report.code();
	}

	@GetMapping(value = "/{code}/export.xlsx",
			produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
	public ResponseEntity<byte[]> exportExcel(@PathVariable String code, @ModelAttribute ReportFilters filters,
			Principal principal) throws java.io.IOException {
		String username = requirePrincipal(principal);
		ReportData report = reportService.generate(code, filters, username);
		return download(exportService.createExcel(report, username), report.code() + ".xlsx",
				"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
	}

	@GetMapping(value = "/{code}/export.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
	public ResponseEntity<byte[]> exportPdf(@PathVariable String code, @ModelAttribute ReportFilters filters,
			Principal principal) throws java.io.IOException, DocumentException {
		String username = requirePrincipal(principal);
		ReportData report = reportService.generate(code, filters, username);
		return download(exportService.createPdf(report, username), report.code() + ".pdf", MediaType.APPLICATION_PDF_VALUE);
	}

	private String requirePrincipal(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to view reports.");
		}
		return principal.getName();
	}

	private ResponseEntity<byte[]> download(byte[] content, String filename, String mediaType) {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.parseMediaType(mediaType));
		headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
		return ResponseEntity.ok().headers(headers).body(content);
	}
}
