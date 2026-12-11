package com.pms.system.systemconfig.service;

import java.math.BigDecimal;

public record ExecutiveAppraisalWeightConfiguration(
		BigDecimal individualWeightPercent,
		BigDecimal corporateWeightPercent) {
}
