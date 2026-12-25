package com.pms.system.pms.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
@Table(name = "tbl_feedback_request")
public class FeedbackRequest {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "request_code", nullable = false, unique = true, length = 30)
	private String requestCode;

	// Employee requesting feedback
	@Column(name = "employee_id", nullable = false)
	private Long employeeId;

	// Internal annual-cycle link; regular feedback requests do not require a context.
	@Column(name = "context_type", length = 30)
	private String contextType;

	@Column(name = "context_id")
	private Long contextId;

	// Feedback type: 360, PEER, SUPERVISOR
	@Column(name = "feedback_type", length = 30)
	private String feedbackType;

	// Deadline for feedback submission
	@Column(name = "deadline")
	private LocalDateTime deadline;

	// Request status: NOMINATIONS, PENDING, COMPLETED, EXPIRED
	@Column(name = "status", length = 30)
	private String status = "PENDING";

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
		createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}
}
