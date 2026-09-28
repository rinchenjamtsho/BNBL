package com.pms.system.pms.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.pms.system.enums.CalibrationStatus;
import com.pms.system.enums.PerformanceRating;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_calibration", uniqueConstraints = {
		@UniqueConstraint(name = "uk_calibration_rating", columnNames = "rating_id") })
public class Calibration {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// Rating being calibrated
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "rating_id", nullable = false)
	private Rating rating;

	// Score before calibration
	@Column(name = "original_score", nullable = false, precision = 5, scale = 2)
	private BigDecimal originalScore;

	// Score after calibration
	@Column(name = "calibrated_score", precision = 5, scale = 2)
	private BigDecimal calibratedScore;

	// Rating before calibration
	@Enumerated(EnumType.STRING)
	@Column(name = "original_rating", nullable = false, length = 30)
	private PerformanceRating originalRating;

	// Rating after calibration
	@Enumerated(EnumType.STRING)
	@Column(name = "calibrated_rating", length = 30)
	private PerformanceRating calibratedRating;

	// Reason is important when rating/score is changed
	@Column(name = "calibration_remarks", length = 1000)
	private String calibrationRemarks;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private CalibrationStatus status = CalibrationStatus.PENDING;

	@Column(name = "calibrated_at")
	private LocalDateTime calibratedAt;

	@Column(name = "calibrated_by", length = 100)
	private String calibratedBy;

	@Column(name = "approved_at")
	private LocalDateTime approvedAt;

	@Column(name = "approved_by", length = 100)
	private String approvedBy;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now();
	}
}
