package com.pms.system.pms.dto;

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
		private Double percentile35;
		private Double percentile50;
		private Double percentile75;
		private Double percentile100;
	}

	@Getter
	@Setter
	@NoArgsConstructor
	public static class AppraiseeResult {
		private Long employeeId;
		private String employeeName;
		private int responseCount;
		private int selfResponseCount;
		private Double selfAverageScore;
		private Double pmsRating;
		private List<QuestionScore> questionScores;
		private List<QuestionScore> selfQuestionScores;
		private List<EvaluatorResult> evaluatorScores;
	}

	@Getter
	@Setter
	@NoArgsConstructor
	public static class QuestionScore {
		private Long questionId;
		private Double averageScore;
		private Integer rating;
	}

	@Getter
	@Setter
	@NoArgsConstructor
	public static class EvaluatorResult {
		private String label;
		private List<EvaluatorQuestionScore> questionScores;
	}

	@Getter
	@Setter
	@NoArgsConstructor
	public static class EvaluatorQuestionScore {
		private Long questionId;
		private Integer score;
	}
}
