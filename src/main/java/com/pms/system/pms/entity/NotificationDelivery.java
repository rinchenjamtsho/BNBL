package com.pms.system.pms.entity;

import java.time.LocalDateTime;
import java.time.ZoneId;

import com.pms.system.enums.NotificationDeliveryStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
@Table(name = "tbl_notification_delivery", uniqueConstraints = {
		@UniqueConstraint(name = "uk_notification_delivery_channel",
				columnNames = { "notification_id", "delivery_channel" }) })
public class NotificationDelivery {

	private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Thimphu");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "notification_id", nullable = false)
	private Long notificationId;

	@Column(name = "delivery_channel", nullable = false, length = 30)
	private String channel = "EMAIL";

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private NotificationDeliveryStatus status = NotificationDeliveryStatus.PENDING;

	@Column(name = "attempt_count", nullable = false)
	private int attemptCount;

	@Column(name = "last_error", length = 2000)
	private String lastError;

	@Column(name = "next_attempt_at")
	private LocalDateTime nextAttemptAt;

	@Column(name = "last_attempt_at")
	private LocalDateTime lastAttemptAt;

	@Column(name = "sent_at")
	private LocalDateTime sentAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now(BUSINESS_TIME_ZONE);
		updatedAt = createdAt;
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now(BUSINESS_TIME_ZONE);
	}
}
