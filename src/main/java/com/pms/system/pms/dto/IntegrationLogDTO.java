package com.pms.system.pms.dto;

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
public class IntegrationLogDTO {

	private Long id;

	private String logCode;

	private String integrationType;

	private String operation;

	private String entityType;

	private Long entityId;

	private String status;

	private String requestData;

	private String responseData;

	private String errorMessage;

	private Long processingTimeMs;

	private String createdAt;
}
