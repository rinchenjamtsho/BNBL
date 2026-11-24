package com.pms.system.pms.entity;

import java.time.LocalDateTime;
import java.time.ZoneId;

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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_notification")
public class Notification {

	private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Thimphu");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "notification_code", nullable = false, unique = true, length = 30)
	private String notificationCode;

	// Recipient employee
	@Column(name = "employee_id", nullable = false)
	private Long employeeId;

	// Notification type: GOAL_APPROVAL, FEEDBACK_REQUEST, APPRAISAL_DEADLINE
	@Column(name = "notification_type", length = 50)
	private String notificationType;

	// Subject
	@Column(name = "subject", length = 200)
	private String subject;

	// Message content
	@Column(name = "message", nullable = false, length = 2000)
	private String message;

	// Link to related entity
	@Column(name = "link", length = 500)
	private String link;

	// Is this notification read?
	@Column(name = "is_read")
	private Boolean isRead = false;

	@Column(name = "in_app_visible", nullable = false, columnDefinition = "boolean not null default true")
	private Boolean inAppVisible = true;

	@Column(name = "read_at")
	private LocalDateTime readAt;

	// Notification priority: LOW, MEDIUM, HIGH, URGENT
	@Column(name = "priority", length = 20)
	private String priority = "MEDIUM";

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
		createdAt = LocalDateTime.now(BUSINESS_TIME_ZONE);
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now(BUSINESS_TIME_ZONE);
	}
}
