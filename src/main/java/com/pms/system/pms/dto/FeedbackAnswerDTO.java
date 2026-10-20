package com.pms.system.pms.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class FeedbackAnswerDTO {

	private Long questionId;
	private String questionText;
	private String category;
	private String answerChoice;
	private Integer score;
}
