package com.pms.system.pms.dto;

import com.pms.system.enums.KpiStatus;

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

	private Long bscPerspectiveId;

	private String bscPerspectiveName;

	private Double weightage;

	private String target;

	private String deadline;

	private KpiStatus status;

	private Double progressPercentage;

	private String employeeComments;

	private String supervisorComments;
}
