package com.pms.system.audit.service.impl;

import java.util.List;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.entity.AuditLog;
import com.pms.system.pms.mapper.AuditLogMapper;
import com.pms.system.pms.repository.AuditLogRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuditLogServiceImpl implements AuditLogService {

	private final AuditLogRepository auditLogRepository;

	private final AuditLogMapper auditLogMapper;

	@Override
	public AuditLogDTO createAuditLog(AuditLogDTO dto) {

		log.info("Creating audit log: {}", dto.getLogCode());

		if (auditLogRepository.existsByLogCode(dto.getLogCode())) {
			throw new IllegalStateException("Audit log code already exists: " + dto.getLogCode());
		}

		AuditLog auditLogEntity = auditLogMapper.toEntity(dto);

		AuditLog savedLog = auditLogRepository.save(auditLogEntity);

		log.info("Audit log created successfully. ID: {}", savedLog.getId());

		return auditLogMapper.toDTO(savedLog);
	}

	@Override
	@Transactional(readOnly = true)
	public List<AuditLogDTO> getAllAuditLogs() {
		return auditLogRepository.findAll().stream().map(auditLogMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public AuditLogDTO getAuditLogById(Long id) {
		AuditLog log = auditLogRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException("Audit log not found with ID: " + id));
		return auditLogMapper.toDTO(log);
	}

	@Override
	@Transactional(readOnly = true)
	public AuditLogDTO getAuditLogByCode(String logCode) {
		AuditLog log = auditLogRepository.findByLogCode(logCode)
				.orElseThrow(() -> new EntityNotFoundException("Audit log not found with code: " + logCode));
		return auditLogMapper.toDTO(log);
	}

	@Override
	@Transactional(readOnly = true)
	public List<AuditLogDTO> getByUserId(Long userId) {
		return auditLogRepository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(auditLogMapper::toDTO)
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<AuditLogDTO> getByUsername(String username) {
		return auditLogRepository.findByUsernameOrderByCreatedAtDesc(username).stream().map(auditLogMapper::toDTO)
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<AuditLogDTO> getByEntityType(AuditEntityType entityType) {
		return auditLogRepository.findByEntityTypeOrderByCreatedAtDesc(entityType).stream().map(auditLogMapper::toDTO)
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<AuditLogDTO> getByEntityTypeAndEntityId(AuditEntityType entityType, Long entityId) {
		return auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId).stream()
				.map(auditLogMapper::toDTO).toList();
	}

	@Override
	public void deleteAuditLog(Long id) {
		throw new IllegalStateException("Audit logs are immutable and cannot be deleted.");
	}
}
