package com.pms.system.pms.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_rating", uniqueConstraints = {
		@UniqueConstraint(name = "uk_rating_performance_plan", columnNames = "performance_plan_id") })
public class Rating {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// One final rating for one performance plan
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "performance_plan_id", nullable = false)
	private PerformancePlan performancePlan;

	// Normally linked to YEAR_END review
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "performance_review_id")
	private PerformanceReview performanceReview;

	// Final calculated score, e.g. 86.50
	@Column(name = "final_score", nullable = false)
	private BigDecimal finalScore;

	// Final performance rating
	@Enumerated(EnumType.STRING)
	@Column(name = "rating", nullable = false, length = 30)
	private PerformanceRating rating;

	@Column(name = "remarks", length = 1000)
	private String remarks;

	@Column(name = "rated_at")
	private LocalDateTime ratedAt;

	@Column(name = "rated_by", length = 100)
	private String ratedBy;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

}
