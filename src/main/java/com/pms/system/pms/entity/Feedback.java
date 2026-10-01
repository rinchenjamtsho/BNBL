package com.pms.system.pms.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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
@Table(name = "tbl_feedback")
public class Feedback {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "feedback_code", nullable = false, unique = true, length = 30)
	private String feedbackCode;

	// Employee receiving feedback
	@Column(name = "employee_id", nullable = false)
	private Long employeeId;

	// Employee providing feedback
	@Column(name = "reviewer_id", nullable = false)
	private Long reviewerId;

	// Link to goal sheet
	@Column(name = "goal_sheet_id")
	private Long goalSheetId;

	// Link to specific goal
	@Column(name = "goal_id")
	private Long goalId;

	// Feedback type: POSITIVE, CONSTRUCTIVE, DEVELOPMENTAL
	@Column(name = "feedback_type", length = 30)
	private String feedbackType;

	// Source: SUPERVISOR, PEER, SELF, 360
	@Column(name = "feedback_source", length = 30)
	private String feedbackSource;

	// Feedback content
	@Column(name = "feedback_content", nullable = false, length = 2000)
	private String feedbackContent;

	// Strengths highlighted
	@Column(name = "strengths", length = 1000)
	private String strengths;

	// Areas for improvement
	@Column(name = "areas_for_improvement", length = 1000)
	private String areasForImprovement;

	// Rating/score (if applicable)
	@Column(name = "rating")
	private Double rating;

	// Is this feedback anonymous?
	@Column(name = "is_anonymous")
	private Boolean isAnonymous = false;

	// Feedback request ID (if this is in response to a request)
	@Column(name = "feedback_request_id")
	private Long feedbackRequestId;

	// Is this feedback acknowledged by the recipient?
	@Column(name = "acknowledged")
	private Boolean acknowledged = false;

	@Column(name = "acknowledged_at")
	private LocalDateTime acknowledgedAt;

	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;

	@Column(name = "created_by", updatable = false, length = 100)
	private String createdBy;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@Column(name = "updated_by", length = 100)
	private String updatedBy;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now();
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now();
	}
}
