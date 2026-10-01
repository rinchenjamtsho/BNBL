package com.pms.system.pms.dto;

import com.pms.system.enums.CheckInType;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceCheckInDTO {

	private Long id;

	private String checkInCode;

	private Long employeeId;

	private String employeeName;

	private Long supervisorId;

	private String supervisorName;

	private Long goalSheetId;

	private String goalSheetTitle;

	private Long goalId;

	private String goalTitle;

	@NotNull(message = "Select a check-in type")
	private CheckInType checkInType;

	private String overallProgress;

	private String achievements;

	private String challenges;

	private String supportNeeded;

	private String actionItems;

	private String nextCheckInDate;

	private String createdAt;

	private String createdBy;
}
