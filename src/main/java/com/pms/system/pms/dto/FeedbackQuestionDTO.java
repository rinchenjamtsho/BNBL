package com.pms.system.pms.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class FeedbackQuestionDTO {

	private Long id;
	private String questionText;
	private String category;
	private String appraiseeRole;
	private String respondentType;
	private Integer displayOrder;
	private Boolean active;
}
