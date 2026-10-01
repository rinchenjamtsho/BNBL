package com.pms.system.systemconfig.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.systemconfig.service.SystemConfigService;
import com.pms.system.pms.dto.SystemConfigDTO;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.mapper.SystemConfigMapper;
import com.pms.system.pms.repository.SystemConfigRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class SystemConfigServiceImpl implements SystemConfigService {

	private final SystemConfigRepository systemConfigRepository;

	private final SystemConfigMapper systemConfigMapper;

	@Override
	public SystemConfigDTO createSystemConfig(SystemConfigDTO dto) {

		log.info("Creating system config: {}", dto.getConfigKey());

		if (systemConfigRepository.existsByConfigKey(dto.getConfigKey())) {
			throw new RuntimeException("System config key already exists: " + dto.getConfigKey());
		}

		SystemConfig config = systemConfigMapper.toEntity(dto);

		if (config.getActive() == null) {
			config.setActive(true);
		}

		if (config.getIsEncrypted() == null) {
			config.setIsEncrypted(false);
		}

		SystemConfig savedConfig = systemConfigRepository.save(config);

		log.info("System config created successfully. ID: {}", savedConfig.getId());

		return systemConfigMapper.toDTO(savedConfig);
	}

	@Override
	@Transactional(readOnly = true)
	public List<SystemConfigDTO> getAllSystemConfigs() {
		return systemConfigRepository.findAll().stream().map(systemConfigMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<SystemConfigDTO> getActiveSystemConfigs() {
		return systemConfigRepository.findByActiveTrueOrderByConfigKeyAsc().stream().map(systemConfigMapper::toDTO)
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public SystemConfigDTO getSystemConfigById(Long id) {
		SystemConfig config = systemConfigRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("System config not found with ID: " + id));
		return systemConfigMapper.toDTO(config);
	}

	@Override
	@Transactional(readOnly = true)
	public SystemConfigDTO getSystemConfigByKey(String configKey) {
		SystemConfig config = systemConfigRepository.findByConfigKey(configKey)
				.orElseThrow(() -> new RuntimeException("System config not found with key: " + configKey));
		return systemConfigMapper.toDTO(config);
	}

	@Override
	@Transactional(readOnly = true)
	public List<SystemConfigDTO> getByConfigType(String configType) {
		return systemConfigRepository.findByConfigTypeOrderByConfigKeyAsc(configType).stream()
				.map(systemConfigMapper::toDTO).toList();
	}

	@Override
	public SystemConfigDTO updateSystemConfig(Long id, SystemConfigDTO dto) {
		log.info("Updating system config ID: {}", id);

		SystemConfig config = systemConfigRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("System config not found with ID: " + id));

		if (dto.getConfigKey() != null && !dto.getConfigKey().equalsIgnoreCase(config.getConfigKey())) {
			if (systemConfigRepository.existsByConfigKey(dto.getConfigKey())) {
				throw new RuntimeException("System config key already exists: " + dto.getConfigKey());
			}
		}

		systemConfigMapper.updateEntity(dto, config);

		SystemConfig updatedConfig = systemConfigRepository.save(config);

		log.info("System config updated successfully. ID: {}", updatedConfig.getId());

		return systemConfigMapper.toDTO(updatedConfig);
	}

	@Override
	public void deactivateSystemConfig(Long id) {
		SystemConfig config = systemConfigRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("System config not found with ID: " + id));
		config.setActive(false);
		systemConfigRepository.save(config);
		log.info("System config deactivated successfully. ID: {}", id);
	}

	@Override
	public void activateSystemConfig(Long id) {
		SystemConfig config = systemConfigRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("System config not found with ID: " + id));
		config.setActive(true);
		systemConfigRepository.save(config);
		log.info("System config activated successfully. ID: {}", id);
	}

	@Override
	public void deleteSystemConfig(Long id) {
		log.info("Deleting system config ID: {}", id);

		SystemConfig config = systemConfigRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("System config not found with ID: " + id));

		systemConfigRepository.delete(config);

		log.info("System config deleted successfully. ID: {}", id);
	}
}
