package com.pms.system.pms.dto;

import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLogDTO {

	private Long id;

	private String logCode;

	private Long userId;

	private String username;

	private AuditActionType actionType;

	private AuditEntityType entityType;

	private Long entityId;

	private String oldValue;

	private String newValue;

	private String ipAddress;

	private String userAgent;

	private String details;

	private String createdAt;
}
