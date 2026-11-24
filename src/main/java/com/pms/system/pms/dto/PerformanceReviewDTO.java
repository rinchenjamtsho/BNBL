package com.pms.system.pms.dto;

import java.util.List;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.enums.ReviewType;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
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

	@NotNull(message = "Select a performance plan")
	private Long performancePlanId;

	private Long employeeId;

	private Long supervisorId;

	private String performancePlanTitle;

	private Long appraisalTemplateId;

	private String appraisalTemplateName;

	private Boolean contractPositionReview;

	private Long osmReviewerId;

	private Long hrChiefReviewerId;

	private Long finalSupervisorId;

	private String osmComments;

	private String hrChiefComments;

	private Double corporateScore;

	private Double individualGoalsheetScore;

	private Double feedback360Score;

	private Double feedback360WeightPercent;

	@NotNull(message = "Select a review type")
	private ReviewType reviewType;

	private String reviewDate;

	@DecimalMin(value = "1.0", message = "Rating 1 is highest; ratings must be between 1 and 5")
	@DecimalMax(value = "5.0", message = "Ratings must be between 1 and 5")
	private Double selfRating;

	@DecimalMin(value = "1.0", message = "Rating 1 is highest; ratings must be between 1 and 5")
	@DecimalMax(value = "5.0", message = "Ratings must be between 1 and 5")
	private Double managerRating;

	private Double finalScore;

	private Double convergedRating;

	private String convergenceFinalizedAt;

	private String convergenceFinalizedBy;

	private List<RatingConvergenceHistoryDTO> ratingHistory;

	private String employeeComments;

	private String managerComments;

	private ReviewStatus status;

	private String submittedAt;

	private String reviewedAt;

	private String reviewedBy;

	private String employeeSignedOffAt;

	private String employeeSignedOffBy;

	private String supervisorSignedOffAt;

	private String supervisorSignedOffBy;

	private String finalRatingReleasedAt;

	private String finalRatingReleasedBy;

	private String createdAt;
}
