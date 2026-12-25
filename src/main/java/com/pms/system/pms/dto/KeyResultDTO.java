package com.pms.system.pms.dto;

import com.pms.system.enums.MeasurementUnit;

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
public class KeyResultDTO {

	private Long id;

	private String keyResultCode;

	private String keyResultTitle;

	private String description;

	private Long goalId;

	private String goalTitle;

	private Double targetValue;

	private Double currentValue;

	private MeasurementUnit measurementUnit;

	private String deadline;

	private Double progressPercentage;

	private Boolean achieved;

	private String achievedAt;
}
