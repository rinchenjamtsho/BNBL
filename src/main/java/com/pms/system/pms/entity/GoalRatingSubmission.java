package com.pms.system.pms.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
@Table(name = "tbl_goal_rating_submission", uniqueConstraints = {
		@UniqueConstraint(name = "uk_goal_rating_rater", columnNames = { "goal_id", "rater_username" })
})
public class GoalRatingSubmission {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "goal_id", nullable = false)
	private Long goalId;

	@Column(name = "rater_username", nullable = false, length = 100)
	private String raterUsername;

	@Column(name = "rating_scale_id", nullable = false)
	private Long ratingScaleId;

	@Column(name = "submitted_at", nullable = false, updatable = false)
	private LocalDateTime submittedAt;

	@PrePersist
	protected void onCreate() {
		if (submittedAt == null) {
			submittedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
		}
	}
}
