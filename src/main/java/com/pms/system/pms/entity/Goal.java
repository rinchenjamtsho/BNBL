package com.pms.system.pms.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.pms.system.enums.KpiStatus;
import com.pms.system.enums.GoalReviewStatus;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_goal")
public class Goal {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "goal_code", nullable = false, unique = true, length = 30)
	private String goalCode;

	@Column(name = "goal_title", nullable = false, length = 200)
	private String goalTitle;

	@Column(name = "description", length = 1000)
	private String description;

	// Link to goal sheet
	@Column(name = "goal_sheet_id", nullable = false)
	private Long goalSheetId;

	@Column(name = "version_number", nullable = false)
	private Integer versionNumber = 1;

	@Column(name = "revision_history", columnDefinition = "TEXT")
	private String revisionHistory;

	// Link to strategic objective/OKR for alignment
	@Column(name = "strategic_objective_id")
	private Long strategicObjectiveId;

	@Column(name = "okr_id")
	private Long okrId;

	// BSC perspective for categorization
	@Column(name = "bsc_perspective_id")
	private Long bscPerspectiveId;

	// Weightage of this goal in the overall goal sheet
	@Column(name = "weightage")
	private Double weightage;

	@Column(name = "weightage_breakdown", columnDefinition = "TEXT")
	private String weightageBreakdown;

	// Target description
	@Column(name = "target", length = 500)
	private String target;

	@Column(name = "unit", length = 100)
	private String unit;

	@Column(name = "sub_milestones", columnDefinition = "TEXT")
	private String subMilestones;

	@Column(name = "baseline", length = 500)
	private String baseline;

	@Column(name = "calculation_method", length = 40)
	private String calculationMethod;

	@Column(name = "evidence_source", length = 500)
	private String evidenceSource;

	@Column(name = "blockers", length = 1000)
	private String blockers;

	@Column(name = "actual_value", length = 1000)
	private String actualValue;

	@Column(name = "actual_value_minimum", precision = 18, scale = 4)
	private BigDecimal actualValueMinimum;

	@Column(name = "actual_value_maximum", precision = 18, scale = 4)
	private BigDecimal actualValueMaximum;

	@Column(name = "manual_score", precision = 10, scale = 2)
	private BigDecimal manualScore;

	@Column(name = "rationale", length = 1000)
	private String rationale;

	// Measures to track the goal
	@Column(name = "measures", length = 500)
	private String measures;

	// Rating guideline for evaluation
	@Column(name = "rating_guideline", length = 1000)
	private String ratingGuideline;

	@Column(name = "rating_1_description", length = 500)
	private String rating1Description;

	@Column(name = "rating_2_description", length = 500)
	private String rating2Description;

	@Column(name = "rating_3_description", length = 500)
	private String rating3Description;

	@Column(name = "rating_4_description", length = 500)
	private String rating4Description;

	@Column(name = "rating_5_description", length = 500)
	private String rating5Description;

	@Column(name = "rating_scale_id")
	private Long ratingScaleId;

	@Column(name = "self_rating_scale_id")
	private Long selfRatingScaleId;

	@Column(name = "self_feedback", length = 1000)
	private String selfFeedback;

	@Column(name = "assigned_employee_id")
	private Long assignedEmployeeId;

	// Additional remarks
	@Column(name = "remarks", length = 1000)
	private String remarks;

	// Deadline for this goal
	@Column(name = "start_date")
	private LocalDateTime startDate;

	@Column(name = "deadline")
	private LocalDateTime deadline;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", length = 30)
	private KpiStatus status = KpiStatus.DRAFT;

	@Column(name = "progress_percentage")
	private Double progressPercentage;

	@Column(name = "employee_completion_saved_at")
	private LocalDateTime employeeCompletionSavedAt;

	@Column(name = "employee_comments", length = 500)
	private String employeeComments;

	@Column(name = "completion_evidence", length = 1000)
	private String completionEvidence;

	@Column(name = "supervisor_comments", length = 500)
	private String supervisorComments;

	@Enumerated(EnumType.STRING)
	@Column(name = "employee_review_status", length = 30)
	private GoalReviewStatus employeeReviewStatus = GoalReviewStatus.PENDING;

	@Column(name = "employee_review_comments", length = 1000)
	private String employeeReviewComments;

	@Column(name = "employee_reviewed_at")
	private LocalDateTime employeeReviewedAt;

	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;

	@Column(name = "created_by", updatable = false, length = 100)
	private String createdBy;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@Column(name = "updated_by", length = 100)
	private String updatedBy;

	@Column(name = "active", nullable = false)
	private Boolean active = true;

	@OneToMany(mappedBy = "goal", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
	private List<Task> tasks = new ArrayList<>();

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}
}
