package com.pms.system.pms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tbl_feedback_request_question", uniqueConstraints = @UniqueConstraint(
		name = "uk_feedback_request_question", columnNames = { "feedback_request_id", "question_id" }))
@Getter
@Setter
@NoArgsConstructor
public class FeedbackRequestQuestion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "feedback_request_id", nullable = false)
	private Long feedbackRequestId;

	@Column(name = "question_id", nullable = false)
	private Long questionId;

	@Column(name = "question_text", nullable = false, length = 1000)
	private String questionText;

	@Column(name = "category", length = 100)
	private String category;

	@Column(name = "respondent_type", length = 30)
	private String respondentType;

	@Column(name = "display_order", nullable = false)
	private Integer displayOrder;
}
