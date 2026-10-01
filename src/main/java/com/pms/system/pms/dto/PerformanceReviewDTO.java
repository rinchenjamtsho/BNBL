package com.pms.system.pms.dto;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.enums.ReviewType;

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
public class PerformanceReviewDTO {

	private Long id;

	private Long performancePlanId;

	private String performancePlanTitle;

	private Long appraisalTemplateId;

	private String appraisalTemplateName;

	private ReviewType reviewType;

	private String reviewDate;

	private Double selfRating;

	private Double managerRating;

	private Double finalScore;

	private String employeeComments;

	private String managerComments;

	private ReviewStatus status;

	private String submittedAt;

	private String reviewedAt;

	private String reviewedBy;

	private String createdAt;
}
