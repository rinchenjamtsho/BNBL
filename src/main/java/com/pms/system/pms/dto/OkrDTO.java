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
public class OkrDTO {

	private Long id;

	private String okrCode;

	private String objective;

	private String keyResult;

	private Long strategicObjectiveId;

	private String strategicObjectiveName;

	private Long performanceCycleId;

	private String performanceCycleName;

	private Long departmentId;

	private String departmentCode;

	private String departmentName;

	private String startDate;

	private String endDate;

	private KpiStatus status;

	private Double progressPercentage;

	private Boolean active;
}
