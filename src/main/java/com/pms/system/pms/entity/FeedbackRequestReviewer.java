package com.pms.system.pms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "tbl_feedback_request_reviewer", uniqueConstraints = @UniqueConstraint(
		name = "uk_feedback_request_reviewer", columnNames = { "feedback_request_id", "reviewer_id" }))
public class FeedbackRequestReviewer {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "feedback_request_id", nullable = false)
	private FeedbackRequest feedbackRequest;

	@Column(name = "reviewer_id", nullable = false)
	private Long reviewerId;

	@Column(name = "reviewer_type", length = 30)
	private String reviewerType;
}
