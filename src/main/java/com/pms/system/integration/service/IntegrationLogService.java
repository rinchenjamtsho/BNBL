package com.pms.system.integration.service;

import java.util.List;

import com.pms.system.pms.dto.IntegrationLogDTO;

public interface IntegrationLogService {

	IntegrationLogDTO createIntegrationLog(IntegrationLogDTO dto);

	List<IntegrationLogDTO> getAllIntegrationLogs();

	IntegrationLogDTO getIntegrationLogById(Long id);

	IntegrationLogDTO getIntegrationLogByCode(String logCode);

	List<IntegrationLogDTO> getByIntegrationType(String integrationType);

	List<IntegrationLogDTO> getByStatus(String status);

	List<IntegrationLogDTO> getByEntityType(String entityType);

	void deleteIntegrationLog(Long id);
}
