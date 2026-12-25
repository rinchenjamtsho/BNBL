package com.pms.system.pms.entity;

import java.time.LocalDateTime;

import com.pms.system.enums.KpiStatus;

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
@Table(name = "tbl_okr")
public class Okr {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "okr_code", nullable = false, unique = true, length = 30)
	private String okrCode;

	@Column(name = "objective", nullable = false, length = 500)
	private String objective;

	@Column(name = "key_result", nullable = false, length = 500)
	private String keyResult;

	// Link to Strategic Objective
	@Column(name = "strategic_objective_id")
	private Long strategicObjectiveId;

	@Column(name = "performance_cycle_id")
	private Long performanceCycleId;

	// Department that owns the OKR
	@Column(name = "department_code", length = 150)
	private String departmentCode;

	@Column(name = "start_date")
	private LocalDateTime startDate;

	@Column(name = "end_date")
	private LocalDateTime endDate;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", length = 30)
	private KpiStatus status = KpiStatus.DRAFT;

	@Column(name = "progress_percentage")
	private Double progressPercentage;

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
		createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}
}
