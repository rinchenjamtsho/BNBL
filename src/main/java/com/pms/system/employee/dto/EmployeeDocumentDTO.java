package com.pms.system.employee.dto;

import java.time.LocalDateTime;

import com.pms.system.employee.enums.EmployeeDocumentType;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EmployeeDocumentDTO {

	private final Long id;
	private final Long employeeId;
	private final EmployeeDocumentType documentType;
	private final String originalFilename;
	private final LocalDateTime uploadedAt;
}
