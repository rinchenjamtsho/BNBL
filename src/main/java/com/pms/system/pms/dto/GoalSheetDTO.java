package com.pms.system.pms.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.pms.system.enums.ApplicationStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GoalSheetDTO {

	private Long id;

	private String sheetCode;

	private String sheetTitle;

	private String templateCode;

	private Long employeeId;

	private String employeeCode;

	private String employeeName;

	private String employeeDesignation;

	private String departmentName;

	private Long performanceCycleId;

	private String performanceCycleName;

	private Integer performanceYear;

	private Long supervisorId;
	private Boolean executiveSetterManaged;

	private String supervisorName;

	private String supervisorDesignation;

	private String supervisorDepartmentName;

	private ApplicationStatus status;

	private String employeeComments;

	private String supervisorComments;

	private String submittedAt;

	private String approvedAt;

	public String getApprovedAtDate() {
		return approvedAt == null || approvedAt.length() < 10 ? "" : approvedAt.substring(0, 10);
	}

	private String approvedBy;

	private String approverName;

	private String approverDesignation;

	private String approverDepartmentName;

	private LocalDateTime corporateResultsSubmittedAt;

	private LocalDateTime corporateResultsApprovedAt;

	private String corporateResultsApprovedBy;

	private BigDecimal corporateResultsScore;

	private String corporateResultsApprovalComments;

	private String revisionRequestedAt;

	private String finalDeadline;

	private String extendedDeadline;

	private Double totalWeightage;

	private BigDecimal totalManualScore;

	private Boolean active;

	private String createdBy;

	private String creatorName;

	private String creatorDesignation;

	private String creatorDepartmentName;

	private List<GoalDTO> goals;
}
