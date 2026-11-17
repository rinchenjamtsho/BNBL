package com.pms.system.pms.dto;

import java.math.BigDecimal;
import java.util.List;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class Feedback360ReportDTO {

	private String cycleName;
	private List<QuestionResult> questions;
	private List<AppraiseeResult> appraisees;

	@Getter
	@Setter
	@NoArgsConstructor
	public static class QuestionResult {
		private Long questionId;
		private String questionText;
		private String category;
	}

	@Getter
	@Setter
	@NoArgsConstructor
	public static class AppraiseeResult {
		private Long employeeId;
		private String employeeName;
		private int responseCount;
		private int selfResponseCount;
		private BigDecimal selfTotalScore;
		private BigDecimal selfAverageScore;
		private BigDecimal selfPercentageScore;
		private List<QuestionScore> selfQuestionScores;
		private List<EvaluatorResult> evaluatorScores;
	}

	@Getter
	@Setter
	@NoArgsConstructor
	public static class QuestionScore {
		private Long questionId;
		private BigDecimal score;
		private String comment;
	}

	@Getter
	@Setter
	@NoArgsConstructor
	public static class EvaluatorResult {
		private String label;
		private BigDecimal totalScore;
		private BigDecimal averageScore;
		private BigDecimal percentageScore;
		private List<EvaluatorQuestionScore> questionScores;
	}

	@Getter
	@Setter
	@NoArgsConstructor
	public static class EvaluatorQuestionScore {
		private Long questionId;
		private BigDecimal score;
		private String comment;
	}
}
