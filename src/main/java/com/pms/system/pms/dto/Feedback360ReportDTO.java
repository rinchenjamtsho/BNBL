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
	}

	@Getter
	@Setter
	@NoArgsConstructor
	public static class QuestionScore {
		private Long questionId;
		private Double averageScore;
		private Integer rating;
	}
}
