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
@Table(name = "tbl_strategic_objective")
public class StrategicObjective {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "objective_code", nullable = false, unique = true, length = 30)
	private String objectiveCode;

	@Column(name = "objective_name", nullable = false, length = 200)
	private String objectiveName;

	@Column(name = "description", length = 1000)
	private String description;

	// Link to BSC Perspective
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "bsc_perspective_id")
	private BscPerspective bscPerspective;

	// Parent objective for cascading/alignment
	@Column(name = "parent_objective_id")
	private Long parentObjectiveId;

	// Level: ORGANIZATIONAL, VERTICAL, DEPARTMENT, INDIVIDUAL
	@Column(name = "objective_level", length = 30)
	private String objectiveLevel;

	@Column(name = "weightage")
	private Double weightage;

	@Column(name = "target_year")
	private Integer targetYear;

	@Column(name = "performance_cycle_id")
	private Long performanceCycleId;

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
