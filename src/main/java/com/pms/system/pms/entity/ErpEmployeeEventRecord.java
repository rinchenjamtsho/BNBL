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

@Entity
@Table(name = "tbl_erp_employee_event")
@Getter
@Setter
@NoArgsConstructor
public class ErpEmployeeEventRecord {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "source_event_id", nullable = false, unique = true, length = 150)
	private String sourceEventId;

	@Column(name = "employee_code", nullable = false, length = 150)
	private String employeeCode;

	@Column(name = "event_type", nullable = false, length = 60)
	private String eventType;

	@Column(name = "source_changed_at", nullable = false)
	private LocalDateTime sourceChangedAt;

	@Column(name = "payload_hash", nullable = false, length = 64)
	private String payloadHash;

	@Column(name = "authenticated_source", length = 100)
	private String authenticatedSource;

	@Column(name = "changed_fields", length = 2000)
	private String changedFields;

	@Column(name = "acknowledgment_status")
	private Integer acknowledgmentStatus;

	@Column(name = "processing_status", nullable = false, length = 30)
	private String processingStatus;

	@Column(name = "result_message", length = 500)
	private String resultMessage;

	@Column(name = "received_at", nullable = false, updatable = false)
	private LocalDateTime receivedAt;

	@Column(name = "processed_at")
	private LocalDateTime processedAt;

	@PrePersist
	protected void onCreate() {
		receivedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}
}
