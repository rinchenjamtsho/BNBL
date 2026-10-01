package com.pms.system.integration.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.integration.service.IntegrationLogService;
import com.pms.system.pms.dto.IntegrationLogDTO;
import com.pms.system.pms.entity.IntegrationLog;
import com.pms.system.pms.mapper.IntegrationLogMapper;
import com.pms.system.pms.repository.IntegrationLogRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class IntegrationLogServiceImpl implements IntegrationLogService {

	private final IntegrationLogRepository integrationLogRepository;

	private final IntegrationLogMapper integrationLogMapper;

	@Override
	public IntegrationLogDTO createIntegrationLog(IntegrationLogDTO dto) {

		log.info("Creating integration log: {}", dto.getLogCode());

		if (integrationLogRepository.existsByLogCode(dto.getLogCode())) {
			throw new RuntimeException("Integration log code already exists: " + dto.getLogCode());
		}

		IntegrationLog integrationLogEntity = integrationLogMapper.toEntity(dto);

		IntegrationLog savedLog = integrationLogRepository.save(integrationLogEntity);

		log.info("Integration log created successfully. ID: {}", savedLog.getId());

		return integrationLogMapper.toDTO(savedLog);
	}

	@Override
	@Transactional(readOnly = true)
	public List<IntegrationLogDTO> getAllIntegrationLogs() {
		return integrationLogRepository.findAll().stream().map(integrationLogMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public IntegrationLogDTO getIntegrationLogById(Long id) {
		IntegrationLog integrationLogEntity = integrationLogRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Integration log not found with ID: " + id));
		return integrationLogMapper.toDTO(integrationLogEntity);
	}

	@Override
	@Transactional(readOnly = true)
	public IntegrationLogDTO getIntegrationLogByCode(String logCode) {
		IntegrationLog integrationLogEntity = integrationLogRepository.findByLogCode(logCode)
				.orElseThrow(() -> new RuntimeException("Integration log not found with code: " + logCode));
		return integrationLogMapper.toDTO(integrationLogEntity);
	}

	@Override
	@Transactional(readOnly = true)
	public List<IntegrationLogDTO> getByIntegrationType(String integrationType) {
		return integrationLogRepository.findByIntegrationTypeOrderByCreatedAtDesc(integrationType).stream()
				.map(integrationLogMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<IntegrationLogDTO> getByStatus(String status) {
		return integrationLogRepository.findByStatusOrderByCreatedAtDesc(status).stream()
				.map(integrationLogMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<IntegrationLogDTO> getByEntityType(String entityType) {
		return integrationLogRepository.findByEntityTypeOrderByCreatedAtDesc(entityType).stream()
				.map(integrationLogMapper::toDTO).toList();
	}

	@Override
	public void deleteIntegrationLog(Long id) {
		log.info("Deleting integration log ID: {}", id);

		IntegrationLog integrationLogEntity = integrationLogRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Integration log not found with ID: " + id));

		integrationLogRepository.delete(integrationLogEntity);

		log.info("Integration log deleted successfully. ID: {}", id);
	}
}
