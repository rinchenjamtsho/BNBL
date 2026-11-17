package com.pms.system.pms.entity;

import java.math.BigDecimal;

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

@Entity
@Table(name = "tbl_feedback_answer", uniqueConstraints = @UniqueConstraint(
		name = "uk_feedback_question_answer", columnNames = { "feedback_id", "question_id" }))
@Getter
@Setter
@NoArgsConstructor
public class FeedbackAnswer {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "feedback_id", nullable = false)
	private Feedback feedback;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "question_id", nullable = false)
	private FeedbackQuestion question;

	@Column(name = "answer_choice", nullable = false, length = 30)
	private String answerChoice;

	@Column(name = "score", nullable = false, precision = 7, scale = 2)
	private BigDecimal score;

	@Column(name = "answer_comment", length = 2000)
	private String comment;
}
