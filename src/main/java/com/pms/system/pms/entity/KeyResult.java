package com.pms.system.pms.entity;

import java.time.LocalDateTime;

import com.pms.system.enums.MeasurementUnit;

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
@Table(name = "tbl_key_result")
public class KeyResult {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "key_result_code", nullable = false, unique = true, length = 30)
	private String keyResultCode;

	@Column(name = "key_result_title", nullable = false, length = 200)
	private String keyResultTitle;

	@Column(name = "description", length = 1000)
	private String description;

	// Link to goal
	@Column(name = "goal_id", nullable = false)
	private Long goalId;

	// Target value
	@Column(name = "target_value")
	private Double targetValue;

	// Current/actual value
	@Column(name = "current_value")
	private Double currentValue;

	@Enumerated(EnumType.STRING)
	@Column(name = "measurement_unit", length = 30)
	private MeasurementUnit measurementUnit;

	// Deadline for this key result
	@Column(name = "deadline")
	private LocalDateTime deadline;

	// Progress percentage
	@Column(name = "progress_percentage")
	private Double progressPercentage;

	@Column(name = "achieved")
	private Boolean achieved = false;

	@Column(name = "achieved_at")
	private LocalDateTime achievedAt;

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
