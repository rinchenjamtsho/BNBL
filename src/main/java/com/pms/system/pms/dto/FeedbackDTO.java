package com.pms.system.pms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeedbackDTO {

	private Long id;

	private String feedbackCode;

	private Long employeeId;

	private String employeeName;

	private Long reviewerId;

	private String reviewerName;

	private Long goalSheetId;

	private String goalSheetTitle;

	private Long goalId;

	private String goalTitle;

	private String feedbackType;

	private String feedbackSource;

	private String feedbackContent;

	private String strengths;

	private String areasForImprovement;

	private Double rating;

	private String notificationPriority;

	private Boolean isAnonymous;

	private Long feedbackRequestId;

	private Boolean acknowledged;

	private String acknowledgedAt;

	private String createdAt;

	private String createdBy;

	private List<FeedbackAnswerDTO> questionnaireAnswers;
}
