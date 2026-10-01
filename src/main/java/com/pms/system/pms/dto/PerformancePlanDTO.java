package com.pms.system.pms.dto;

import com.pms.system.enums.PerformancePlanStatus;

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
public class PerformancePlanDTO {

	private Long id;

	private String planCode;

	private Long employeeId;

	private String employeeName;

	private Long performanceCycleId;

	private String performanceCycleName;

	private String planTitle;

	private String employeeComments;

	private String managerComments;

	private PerformancePlanStatus status;

	private String submittedAt;

	private String approvedAt;

	private String approvedBy;

	private String createdAt;

	private String createdBy;
}
