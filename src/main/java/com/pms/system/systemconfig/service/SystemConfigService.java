package com.pms.system.systemconfig.service;

import java.math.BigDecimal;
import java.util.List;

import com.pms.system.pms.dto.SystemConfigDTO;
import com.pms.system.pms.dto.ExecutiveAppraisalWeightProposalDTO;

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

	void proposeExecutiveAppraisalWeights(ExecutiveAppraisalWeightProposalDTO proposal, String username);

	void approveExecutiveAppraisalWeights(ExecutiveAppraisalWeightProposalDTO proposal, String username);

	ExecutiveAppraisalWeightConfiguration getExecutiveAppraisalWeightConfiguration();

	ExecutiveAppraisalWeightConfiguration getExecutiveAppraisalWeightConfiguration(
			Integer performanceYear, String designation);

	void updateExecutiveAppraisalWeightConfiguration(
			BigDecimal individualWeightPercent, BigDecimal corporateWeightPercent, String username);
}
