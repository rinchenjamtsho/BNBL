package com.pms.system.pms.dto;

import java.math.BigDecimal;
import java.util.List;

public record Feedback360FinalReportDTO(
		String cycleName,
		Integer cycleYear,
		String employeeName,
		String designation,
		String department,
		String feedbackCode,
		boolean scoreReleased,
		BigDecimal finalScore,
		String unavailableMessage,
		List<QuestionResult> questions,
		List<CompetencyResult> competencies,
		List<CompetencyResult> strengths,
		List<CompetencyResult> developmentNeeds,
		String selfRadarPoints,
		String othersRadarPoints) {

	public record QuestionResult(
			int questionNumber,
			String category,
			String questionText,
			BigDecimal selfAverageScore,
			BigDecimal othersAverageScore,
			BigDecimal percentileRank,
			BigDecimal quartileRating,
			BigDecimal selfBarWidthPercent,
			BigDecimal othersBarWidthPercent) {
	}

	public record CompetencyResult(
			String category,
			BigDecimal selfAverageScore,
			BigDecimal othersAverageScore,
			BigDecimal percentileRank) {
		public CompetencyResult(String category, BigDecimal selfAverageScore, BigDecimal othersAverageScore) {
			this(category, selfAverageScore, othersAverageScore, null);
		}
	}
}
