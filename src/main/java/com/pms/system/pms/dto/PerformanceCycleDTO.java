package com.pms.system.pms.dto;

import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.enums.PerformanceCycleStatus;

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
public class PerformanceCycleDTO {

	private Long id;

	private String cycleCode;

	private String cycleName;

	@NotNull(message = "Select a performance cycle type")
	private AppraisalCycleType cycleType;

	private Integer performanceYear;

	private String startDate;

	private String endDate;

	private String planningStartDate;

	private String planningEndDate;

	private String midYearStartDate;

	private String midYearEndDate;

	private String appraisalStartDate;

	private String appraisalEndDate;

	private PerformanceCycleStatus status;

	private Boolean active;
}
