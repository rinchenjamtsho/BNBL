package com.pms.system.pms.entity;

import java.time.LocalDateTime;

import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "tbl_audit_log")
public class AuditLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "log_code", nullable = false, unique = true, length = 30)
	private String logCode;

	// User who performed the action
	@Column(name = "user_id")
	private Long userId;

	@Column(name = "username", length = 100)
	private String username;

	// Action type: CREATE, UPDATE, DELETE, LOGIN, LOGOUT
	@Enumerated(EnumType.STRING)
	@Column(name = "action_type", length = 30)
	private AuditActionType actionType;

	// Entity type: EMPLOYEE, GOAL_SHEET, FEEDBACK, etc.
	@Enumerated(EnumType.STRING)
	@Column(name = "entity_type", length = 50)
	private AuditEntityType entityType;

	// Entity ID
	@Column(name = "entity_id")
	private Long entityId;

	// Old value (for updates)
	@Column(name = "old_value", columnDefinition = "TEXT")
	private String oldValue;

	// New value
	@Column(name = "new_value", columnDefinition = "TEXT")
	private String newValue;

	// IP address
	@Column(name = "ip_address", length = 50)
	private String ipAddress;

	// User agent
	@Column(name = "user_agent", length = 500)
	private String userAgent;

	// Additional details
	@Column(name = "details", columnDefinition = "TEXT")
	private String details;

	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}
}
