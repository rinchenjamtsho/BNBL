package com.pms.system.pms.dto;

import com.pms.system.enums.KpiStatus;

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
public class GoalDTO {

	private Long id;

	private String goalCode;

	private String goalTitle;

	private String description;

	private Long goalSheetId;

	private String goalSheetTitle;

	private Long strategicObjectiveId;

	private String strategicObjectiveName;

	private Long okrId;

	private String okrName;

	@NotNull(message = "Select a BSC perspective")
	private Long bscPerspectiveId;

	private String bscPerspectiveName;

	private Double weightage;

	private String target;

	private String measures;

	private String ratingGuideline;

	private Long ratingScaleId;

	private String ratingDone;

	private Double totalPercentageAfterRating;

	private Long assignedEmployeeId;

	private String assignedEmployeeName;

	private String remarks;

	private String deadline;

	private KpiStatus status;

	private Double progressPercentage;

	private String employeeComments;

	private String supervisorComments;
}
