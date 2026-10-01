package com.pms.system.audit.service;

import java.util.List;

import com.pms.system.pms.dto.AuditLogDTO;

public interface AuditLogService {

	AuditLogDTO createAuditLog(AuditLogDTO dto);

	List<AuditLogDTO> getAllAuditLogs();

	AuditLogDTO getAuditLogById(Long id);

	AuditLogDTO getAuditLogByCode(String logCode);

	List<AuditLogDTO> getByUserId(Long userId);

	List<AuditLogDTO> getByUsername(String username);

	List<AuditLogDTO> getByEntityType(String entityType);

	List<AuditLogDTO> getByEntityTypeAndEntityId(String entityType, Long entityId);

	void deleteAuditLog(Long id);
}
