package com.pms.system.pms.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.enums.ReviewType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_performance_review", uniqueConstraints = {
		@UniqueConstraint(name = "uk_plan_review_type", columnNames = { "performance_plan_id", "review_type" }) })
public class PerformanceReview {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// Performance plan being reviewed
	@Column(name = "performance_plan_id", nullable = false)
	private Long performancePlanId;

	// Appraisal template for this review
	@Column(name = "appraisal_template_id")
	private Long appraisalTemplateId;

	@Column(name = "contract_position_review")
	private Boolean contractPositionReview = false;

	@Column(name = "osm_reviewer_id")
	private Long osmReviewerId;

	@Column(name = "hr_chief_reviewer_id")
	private Long hrChiefReviewerId;

	@Column(name = "final_supervisor_id")
	private Long finalSupervisorId;

	@Column(name = "osm_comments", length = 1000)
	private String osmComments;

	@Column(name = "hr_chief_comments", length = 1000)
	private String hrChiefComments;

	@Column(name = "corporate_score")
	private BigDecimal corporateScore;

	@Column(name = "individual_goalsheet_score")
	private BigDecimal individualGoalsheetScore;

	@Column(name = "individual_weight_percent", precision = 9, scale = 6)
	private BigDecimal individualWeightPercent;

	@Column(name = "corporate_weight_percent", precision = 9, scale = 6)
	private BigDecimal corporateWeightPercent;

	@Column(name = "feedback_360_score", precision = 5, scale = 2)
	private BigDecimal feedback360Score;

	@Column(name = "feedback_360_weight_percent", precision = 5, scale = 2)
	private BigDecimal feedback360WeightPercent;

	// MID_YEAR or YEAR_END
	@Enumerated(EnumType.STRING)
	@Column(name = "review_type", nullable = false, length = 30)
	private ReviewType reviewType;

	@Column(name = "review_date")
	private LocalDate reviewDate;

	// Overall employee self rating
	@Column(name = "self_rating")
	private BigDecimal selfRating;

	// Overall manager rating
	@Column(name = "manager_rating")
	private BigDecimal managerRating;

	// Calculated/final review score
	@Column(name = "final_score")
	private BigDecimal finalScore;

	@Column(name = "converged_rating", precision = 5, scale = 2)
	private BigDecimal convergedRating;

	@Column(name = "convergence_finalized_at")
	private LocalDateTime convergenceFinalizedAt;

	@Column(name = "convergence_finalized_by", length = 100)
	private String convergenceFinalizedBy;

	@Column(name = "employee_comments", length = 1000)
	private String employeeComments;

	@Column(name = "manager_comments", length = 1000)
	private String managerComments;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private ReviewStatus status = ReviewStatus.DRAFT;

	@Column(name = "submitted_at")
	private LocalDateTime submittedAt;

	@Column(name = "reviewed_at")
	private LocalDateTime reviewedAt;

	@Column(name = "reviewed_by", length = 100)
	private String reviewedBy;

	@Column(name = "employee_signed_off_at")
	private LocalDateTime employeeSignedOffAt;

	@Column(name = "employee_signed_off_by", length = 100)
	private String employeeSignedOffBy;

	@Column(name = "supervisor_signed_off_at")
	private LocalDateTime supervisorSignedOffAt;

	@Column(name = "supervisor_signed_off_by", length = 100)
	private String supervisorSignedOffBy;

	@Column(name = "final_rating_released_at")
	private LocalDateTime finalRatingReleasedAt;

	@Column(name = "final_rating_released_by", length = 100)
	private String finalRatingReleasedBy;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

}
