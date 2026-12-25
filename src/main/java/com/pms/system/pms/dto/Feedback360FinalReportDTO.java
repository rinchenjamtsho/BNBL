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
		List<QuestionInsight> strengths,
		List<QuestionInsight> developmentNeeds,
		String selfRadarPoints,
		String othersRadarPoints,
		Long employeeId,
		int raterCount,
		BigDecimal lowerPercentile,
		BigDecimal medianPercentile,
		BigDecimal upperPercentile,
		ScoreMapping responseScale) {

	public Feedback360FinalReportDTO(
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
		this(cycleName, cycleYear, employeeName, designation, department, feedbackCode, scoreReleased, finalScore,
				unavailableMessage, questions, competencies, strengths.stream().map(value ->
						new QuestionInsight(0, value.category(), value.category(), value.othersAverageScore(),
							null)).toList(),
				developmentNeeds.stream().map(value ->
						new QuestionInsight(0, value.category(), value.category(), value.othersAverageScore(),
							null)).toList(),
				selfRadarPoints, othersRadarPoints, null, 0, BigDecimal.valueOf(35), BigDecimal.valueOf(50),
				BigDecimal.valueOf(75), new ScoreMapping(
						BigDecimal.valueOf(12), BigDecimal.valueOf(7), BigDecimal.valueOf(4),
						BigDecimal.valueOf(2), BigDecimal.ZERO));
	}

	public record QuestionResult(
			int questionNumber,
			String category,
			String questionText,
			BigDecimal selfAverageScore,
			BigDecimal othersAverageScore,
			BigDecimal percentileRank,
			BigDecimal quartileRating,
			BigDecimal selfBarWidthPercent,
			BigDecimal othersBarWidthPercent,
			BigDecimal p35Score,
			BigDecimal p50Score,
			BigDecimal p75Score,
			BigDecimal p100Score,
			int validResponseCount,
			int topBoxResponseCount,
			BigDecimal topBoxPercentage,
			BigDecimal selfOthersDifference,
			BigDecimal p50BarWidthPercent,
			BigDecimal p75BarWidthPercent) {
		public QuestionResult(int questionNumber, String category, String questionText, BigDecimal selfAverageScore,
				BigDecimal othersAverageScore, BigDecimal percentileRank, BigDecimal quartileRating,
				BigDecimal selfBarWidthPercent, BigDecimal othersBarWidthPercent) {
			this(questionNumber, category, questionText, selfAverageScore, othersAverageScore, percentileRank,
					quartileRating, selfBarWidthPercent, othersBarWidthPercent, null, null, null, null,
					0, 0, null, null, null, null);
		}
	}

	public record CompetencyResult(
			String category,
			BigDecimal selfAverageScore,
			BigDecimal othersAverageScore,
			BigDecimal percentileRank,
			BigDecimal selfBarWidthPercent,
			BigDecimal othersBarWidthPercent) {
		public CompetencyResult(String category, BigDecimal selfAverageScore, BigDecimal othersAverageScore,
				BigDecimal percentileRank) {
			this(category, selfAverageScore, othersAverageScore, percentileRank, BigDecimal.ZERO, BigDecimal.ZERO);
		}

		public CompetencyResult(String category, BigDecimal selfAverageScore, BigDecimal othersAverageScore) {
			this(category, selfAverageScore, othersAverageScore, null);
		}
	}

	public record QuestionInsight(
			int questionNumber,
			String category,
			String questionText,
			BigDecimal averageScore,
			BigDecimal percentileBenchmarkScore) {
	}

	public record ScoreMapping(
			BigDecimal almostAlways,
			BigDecimal often,
			BigDecimal sometimes,
			BigDecimal rarely,
			BigDecimal never) {
	}
}
