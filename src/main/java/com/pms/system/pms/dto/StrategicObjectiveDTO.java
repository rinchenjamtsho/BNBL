package com.pms.system.pms.dto;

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
public class StrategicObjectiveDTO {

	private Long id;

	private String objectiveCode;

	private String objectiveName;

	private String description;

	private Long bscPerspectiveId;

	private String bscPerspectiveName;

	private Long parentObjectiveId;

	private String parentObjectiveName;

	private String objectiveLevel;

	private Double weightage;

	private Integer targetYear;

	private Long performanceCycleId;

	private String performanceCycleName;

	private Boolean active;
}
