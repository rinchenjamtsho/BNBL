package com.pms.system.pms.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_rating_convergence_history")
public class RatingConvergenceHistory {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "performance_review_id", nullable = false)
	private Long performanceReviewId;

	@Column(name = "previous_rating", precision = 5, scale = 2)
	private BigDecimal previousRating;

	@Column(name = "new_rating", nullable = false, precision = 5, scale = 2)
	private BigDecimal newRating;

	@Column(name = "actor_employee_id", nullable = false)
	private Long actorEmployeeId;

	@Column(name = "actor_username", nullable = false, length = 100)
	private String actorUsername;

	@Column(name = "actor_designation", length = 450)
	private String actorDesignation;

	@Column(name = "remarks", nullable = false, length = 1000)
	private String remarks;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}
}
