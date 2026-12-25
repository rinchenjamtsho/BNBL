package com.pms.system.pms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tbl_feedback_question")
@Getter
@Setter
@NoArgsConstructor
public class FeedbackQuestion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "question_text", nullable = false, length = 1000)
	private String questionText;

	@Column(name = "category", length = 100)
	private String category;

	@Column(name = "appraisee_role", length = 30)
	private String appraiseeRole;

	@Column(name = "respondent_type", length = 30)
	private String respondentType;

	@Column(name = "display_order", nullable = false)
	private Integer displayOrder = 0;

	@Column(name = "active", nullable = false)
	private Boolean active = true;

	@Column(name = "created_at", updatable = false)
	private java.time.LocalDateTime createdAt;

	@Column(name = "updated_at")
	private java.time.LocalDateTime updatedAt;

	@PrePersist
	protected void onCreate() {
		createdAt = java.time.LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = java.time.LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}
}
