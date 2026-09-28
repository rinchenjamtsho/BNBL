package com.pms.system.pms.entity;

import java.time.LocalDateTime;

import com.pms.system.enums.PerformancePlanStatus;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_performance_plan", uniqueConstraints = {
		@UniqueConstraint(name = "uk_employee_performance_cycle", columnNames = { "employee_id",
				"performance_cycle_id" }) })
public class PerformancePlan {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// Employee whose performance is being evaluated
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "employee_id", nullable = false)
	private Employee employee;

	// Performance cycle, e.g. Annual Performance 2026
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "performance_cycle_id", nullable = false)
	private PerformanceCycle performanceCycle;

	@Column(name = "plan_title", length = 150)
	private String planTitle;

	@Column(name = "employee_comments", length = 500)
	private String employeeComments;

	@Column(name = "manager_comments", length = 500)
	private String managerComments;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private PerformancePlanStatus status = PerformancePlanStatus.DRAFT;

	@Column(name = "submitted_at")
	private LocalDateTime submittedAt;

	@Column(name = "approved_at")
	private LocalDateTime approvedAt;

	@Column(name = "approved_by", length = 100)
	private String approvedBy;

	@Column(name = "created_at")
	private LocalDateTime createdAt;

	@Column(name = "created_by", length = 100)
	private String createdBy;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@Column(name = "updated_by", length = 100)
	private String updatedBy;
}
