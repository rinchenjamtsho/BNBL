package com.pms.system.employee.dto;

import org.springframework.core.io.Resource;

public record EmployeeDocumentDownload(EmployeeDocumentDTO document, Resource resource, String contentType) {
}
