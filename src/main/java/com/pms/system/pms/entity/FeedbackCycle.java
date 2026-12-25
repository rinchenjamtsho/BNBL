package com.pms.system.pms.entity;

import java.time.LocalDate;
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
@Table(name = "tbl_feedback_cycle")
public class FeedbackCycle {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "cycle_name", nullable = false, length = 150)
	private String cycleName;

	@Column(name = "cycle_year", nullable = false)
	private Integer cycleYear;

	@Column(name = "start_date", nullable = false)
	private LocalDate startDate;

	@Column(name = "submission_deadline", nullable = false)
	private LocalDate submissionDeadline;

	@Column(name = "status", nullable = false, length = 30)
	private String status = "DRAFT";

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
