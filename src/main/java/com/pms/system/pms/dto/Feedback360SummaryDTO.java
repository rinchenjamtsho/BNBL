package com.pms.system.pms.dto;

import java.math.BigDecimal;
import java.util.List;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class Feedback360SummaryDTO {

	private String cycleName;
	private String employeeName;
	private BigDecimal finalScore;
	private String summaryNarrative;
	private boolean categorySummaryReleased;
	private List<QuestionSummary> questionSummaries;

	@Getter
	@Setter
	@NoArgsConstructor
	public static class QuestionSummary {
		private String questionText;
		private String category;
		private BigDecimal averageScore;
		private BigDecimal quartileRating;
	}
}
