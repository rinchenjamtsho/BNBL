package com.pms.system.pms.dto;

import java.math.BigDecimal;

import com.pms.system.enums.CompetencyType;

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
public class CompetencyDTO {

	private Long id;

	private String competencyCode;

	private String competencyName;

	private String description;

	private CompetencyType competencyType;

	private BigDecimal defaultWeightage;

	private Boolean active;
}
