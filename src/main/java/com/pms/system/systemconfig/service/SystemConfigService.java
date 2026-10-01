package com.pms.system.systemconfig.service;

import java.util.List;

import com.pms.system.pms.dto.SystemConfigDTO;

public interface SystemConfigService {

	SystemConfigDTO createSystemConfig(SystemConfigDTO dto);

	List<SystemConfigDTO> getAllSystemConfigs();

	List<SystemConfigDTO> getActiveSystemConfigs();

	SystemConfigDTO getSystemConfigById(Long id);

	SystemConfigDTO getSystemConfigByKey(String configKey);

	List<SystemConfigDTO> getByConfigType(String configType);

	SystemConfigDTO updateSystemConfig(Long id, SystemConfigDTO dto);

	void deactivateSystemConfig(Long id);

	void activateSystemConfig(Long id);

	void deleteSystemConfig(Long id);
}
