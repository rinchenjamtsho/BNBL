package com.pms.system.pms.entity;

import java.time.LocalDateTime;

import com.pms.system.enums.CheckInType;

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
@Table(name = "tbl_performance_check_in")
public class PerformanceCheckIn {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "check_in_code", nullable = false, unique = true, length = 30)
	private String checkInCode;

	// Employee who is being checked in
	@Column(name = "employee_id", nullable = false)
	private Long employeeId;

	// Supervisor/Manager conducting the check-in
	@Column(name = "supervisor_id", nullable = false)
	private Long supervisorId;

	// Link to goal sheet
	@Column(name = "goal_sheet_id")
	private Long goalSheetId;

	// Link to specific goal
	@Column(name = "goal_id")
	private Long goalId;

	// Check-in type: SCHEDULED, AD_HOC
	@Enumerated(EnumType.STRING)
	@Column(name = "check_in_type", length = 30)
	private CheckInType checkInType;

	// Overall progress assessment
	@Column(name = "overall_progress", length = 500)
	private String overallProgress;

	// Achievements
	@Column(name = "achievements", length = 1000)
	private String achievements;

	// Challenges/Blockers
	@Column(name = "challenges", length = 1000)
	private String challenges;

	// Support needed
	@Column(name = "support_needed", length = 500)
	private String supportNeeded;

	// Action items
	@Column(name = "action_items", length = 1000)
	private String actionItems;

	// Next check-in date
	@Column(name = "next_check_in_date")
	private LocalDateTime nextCheckInDate;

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
