package com.pms.system.integration.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ErpEmployeeEvent(
		@NotBlank String eventId,
		@NotBlank String eventType,
		@NotNull LocalDateTime sourceChangedAt,
		@NotBlank String employeeCode,
		@NotBlank String employeeName,
		@NotBlank String employeeStatus,
		String companyCode,
		String companyName,
		String gender,
		String designationCode,
		String positionJobTitle,
		String roleBand,
		String roleLevel,
		String employeeTypeCode,
		String employmentType,
		String departmentCode,
		String department,
		String verticalCode,
		String vertical,
		String branchCode,
		String branch,
		String email,
		String mobileNumber,
		LocalDate dateOfJoining,
		String managerEmployeeCode) {
}
