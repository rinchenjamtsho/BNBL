package com.pms.system.pms.entity;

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
@Table(name = "tbl_integration_log")
public class IntegrationLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "log_code", nullable = false, unique = true, length = 30)
	private String logCode;

	// Integration type: ERPNEXT_SYNC, EMAIL_SERVICE
	@Column(name = "integration_type", length = 50)
	private String integrationType;

	// Operation: READ, SYNC, UPDATE
	@Column(name = "operation", length = 30)
	private String operation;

	// Entity being synced: EMPLOYEE, DEPARTMENT, DESIGNATION
	@Column(name = "entity_type", length = 50)
	private String entityType;

	// Entity ID
	@Column(name = "entity_id")
	private Long entityId;

	// Status: SUCCESS, FAILED, PARTIAL
	@Column(name = "status", length = 30)
	private String status;

	// Request data
	@Column(name = "request_data", columnDefinition = "TEXT")
	private String requestData;

	// Response data
	@Column(name = "response_data", columnDefinition = "TEXT")
	private String responseData;

	// Error message if failed
	@Column(name = "error_message", columnDefinition = "TEXT")
	private String errorMessage;

	// Processing time in milliseconds
	@Column(name = "processing_time_ms")
	private Long processingTimeMs;

	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}
}
