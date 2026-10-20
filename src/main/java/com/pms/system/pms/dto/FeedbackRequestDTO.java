package com.pms.system.pms.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeedbackRequestDTO {

	private Long id;

	private String requestCode;

	private Long employeeId;

	private String employeeName;

	private String contextType;

	private Long contextId;

	private String contextTitle;

	private String feedbackType;

	private List<Long> reviewerIds;

	private Integer assignedReviewerCount;

	private Integer responsesReceived;

	private String reviewerMixSummary;

	private Boolean selfAssessmentSubmitted;

	private String completionStatus;

	private Double pmsRating;

	private String deadline;

	private String status;

	private String createdAt;

	private String createdBy;
}
