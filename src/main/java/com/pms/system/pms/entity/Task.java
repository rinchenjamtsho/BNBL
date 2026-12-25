package com.pms.system.pms.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLDelete;

import java.time.LocalDateTime;

@Entity
@Table(name = "task")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@SQLDelete(sql = "UPDATE task SET active = false WHERE id = ?")
public class Task {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "task_title", nullable = false, length = 200)
	private String taskTitle;

	@Column(name = "task_detail", length = 1000)
	private String taskDetail;

	@Column(name = "supporting_document", length = 500)
	private String supportingDocument;

	@Column(name = "supporting_document_path", length = 500)
	private String supportingDocumentPath;

	@Column(name = "completion_percentage")
	private Double completionPercentage;

	@Column(name = "goal_id")
	private Long goalId;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "goal_id", insertable = false, updatable = false)
	private Goal goal;

	@Column(name = "active")
	@Builder.Default
	private Boolean active = true;

	@Column(name = "created_at")
	private LocalDateTime createdAt;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@Column(name = "updated_by")
	private Long updatedBy;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
		updatedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}
}
