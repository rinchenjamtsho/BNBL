package com.pms.system.pms.dto;

import java.math.BigDecimal;

public record ExecutiveFinalRatingDTO(
		Long performanceReviewId,
		String performancePlanTitle,
		String performanceCycleName,
		Integer performanceYear,
		BigDecimal individualGoalsheetScore,
		BigDecimal corporateScore,
		BigDecimal individualWeightPercent,
		BigDecimal corporateWeightPercent,
		BigDecimal individualWeightedScore,
		BigDecimal corporateWeightedScore,
		BigDecimal finalScore,
		boolean readyToFinalize,
		boolean finalRatingReleased,
		String statusMessage) {
}
