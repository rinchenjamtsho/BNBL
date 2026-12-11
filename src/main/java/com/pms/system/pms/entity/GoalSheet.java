package com.pms.system.pms.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.pms.system.enums.ApplicationStatus;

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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_goal_sheet")
public class GoalSheet {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "sheet_code", nullable = false, unique = true, length = 30)
	private String sheetCode;

	@Column(name = "sheet_title", nullable = false, length = 200)
	private String sheetTitle;

	@Column(name = "template_code", length = 50)
	private String templateCode;

	// Employee whose goal sheet this is
	@Column(name = "employee_id", nullable = true)
	private Long employeeId;

	// Performance cycle for this goal sheet
	@Column(name = "performance_cycle_id", nullable = false)
	private Long performanceCycleId;

	// Supervisor who assigned/approved the goal sheet
	@Column(name = "supervisor_id")
	private Long supervisorId;

	@Column(name = "executive_setter_managed", nullable = false)
	private boolean executiveSetterManaged;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private ApplicationStatus status = ApplicationStatus.DRAFT;

	@Column(name = "employee_comments", length = 1000)
	private String employeeComments;

	@Column(name = "supervisor_comments", length = 1000)
	private String supervisorComments;

	@Column(name = "submitted_at")
	private LocalDateTime submittedAt;

	@Column(name = "approved_at")
	private LocalDateTime approvedAt;

	@Column(name = "approved_by", length = 100)
	private String approvedBy;

	@Column(name = "corporate_results_submitted_at")
	private LocalDateTime corporateResultsSubmittedAt;

	@Column(name = "corporate_results_approved_at")
	private LocalDateTime corporateResultsApprovedAt;

	@Column(name = "corporate_results_approved_by", length = 100)
	private String corporateResultsApprovedBy;

	@Column(name = "corporate_results_score", precision = 10, scale = 2)
	private BigDecimal corporateResultsScore;

	@Column(name = "corporate_results_approval_comments", length = 1000)
	private String corporateResultsApprovalComments;

	@Column(name = "revision_requested_at")
	private LocalDateTime revisionRequestedAt;

	@Column(name = "final_deadline")
	private LocalDateTime finalDeadline;

	@Column(name = "extended_deadline")
	private LocalDateTime extendedDeadline;

	@Column(name = "total_weightage")
	private Double totalWeightage;

	@Column(name = "active", nullable = false)
	private Boolean active = true;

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
