package com.pms.system.pms.dto;

import com.pms.system.enums.ApplicationStatus;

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
public class GoalSheetDTO {

	private Long id;

	private String sheetCode;

	private String sheetTitle;

	private Long employeeId;

	private String employeeName;

	private Long performanceCycleId;

	private String performanceCycleName;

	private Long supervisorId;

	private String supervisorName;

	private ApplicationStatus status;

	private String employeeComments;

	private String supervisorComments;

	private String submittedAt;

	private String approvedAt;

	private String revisionRequestedAt;

	private String finalDeadline;

	private String extendedDeadline;

	private Double totalWeightage;

	private Boolean active;
}
