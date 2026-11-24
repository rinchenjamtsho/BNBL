package com.pms.system.pms.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ExecutiveAppraisalWeightProposalDTO(
		@NotNull @Min(2000) @Max(9999) Integer performanceYear,
		@NotBlank @Size(max = 40) String designation,
		@NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal individualWeightPercent,
		@NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal corporateWeightPercent) {
}
