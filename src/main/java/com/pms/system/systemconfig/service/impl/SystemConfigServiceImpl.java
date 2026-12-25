package com.pms.system.systemconfig.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.ExecutiveAppraisalWeightProposalDTO;
import com.pms.system.systemconfig.service.SystemConfigService;
import com.pms.system.systemconfig.service.ExecutiveAppraisalWeightConfiguration;
import com.pms.system.pms.dto.SystemConfigDTO;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.mapper.SystemConfigMapper;
import com.pms.system.pms.repository.SystemConfigRepository;
import com.pms.system.systemconfig.ExecutiveAppraisalWeightKeys;
import com.pms.system.systemconfig.Feedback360ScoreMapping;
import com.pms.system.systemconfig.Feedback360ThresholdConfigKeys;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class SystemConfigServiceImpl implements SystemConfigService {

	private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
	private static final BigDecimal DEFAULT_INDIVIDUAL_WEIGHT_PERCENT = BigDecimal.valueOf(60);
	private static final BigDecimal DEFAULT_CORPORATE_WEIGHT_PERCENT = BigDecimal.valueOf(40);

	private final SystemConfigRepository systemConfigRepository;
	private final FeedbackAnswerRepository feedbackAnswerRepository;
	private final SystemConfigMapper systemConfigMapper;
	private final UserRepository userRepository;
	private final AuditLogService auditLogService;

	@Override
	public SystemConfigDTO createSystemConfig(SystemConfigDTO dto) {

		log.info("Creating system config: {}", dto.getConfigKey());
		requireGenericConfigKey(dto.getConfigKey());
		ensureScoreMappingCanChange(dto.getConfigKey());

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
		return systemConfigRepository.findAll().stream()
				.filter(config -> !isManagedConfig(config))
				.map(systemConfigMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<SystemConfigDTO> getActiveSystemConfigs() {
		return systemConfigRepository.findByActiveTrueOrderByConfigKeyAsc().stream()
				.filter(config -> !isManagedConfig(config))
				.map(systemConfigMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public SystemConfigDTO getSystemConfigById(Long id) {
		SystemConfig config = systemConfigRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("System config not found with ID: " + id));
		requireGenericConfigKey(config.getConfigKey());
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
				.filter(config -> !isManagedConfig(config))
				.map(systemConfigMapper::toDTO).toList();
	}

	@Override
	public SystemConfigDTO updateSystemConfig(Long id, SystemConfigDTO dto) {
		log.info("Updating system config ID: {}", id);

		SystemConfig config = systemConfigRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("System config not found with ID: " + id));
		requireGenericConfigKey(config.getConfigKey());
		requireGenericConfigKey(dto.getConfigKey());
		String updatedKey = dto.getConfigKey() == null ? config.getConfigKey() : dto.getConfigKey();
		if (Feedback360ScoreMapping.isScoreMappingKey(config.getConfigKey())
				&& !updatedKey.equalsIgnoreCase(config.getConfigKey())) {
			throw new IllegalArgumentException("360 score mapping keys cannot be renamed.");
		}
		boolean mappingKeyChanged = !Objects.equals(config.getConfigKey(), updatedKey)
				|| !Objects.equals(config.getConfigValue(), dto.getConfigValue())
				|| (dto.getActive() != null && !Objects.equals(config.getActive(), dto.getActive()));
		if (mappingKeyChanged && (Feedback360ScoreMapping.isScoreMappingKey(config.getConfigKey())
				|| Feedback360ScoreMapping.isScoreMappingKey(updatedKey))) {
			ensureScoreMappingCanChange(Feedback360ScoreMapping.isScoreMappingKey(config.getConfigKey())
					? config.getConfigKey() : updatedKey);
		}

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
		requireGenericConfigKey(config.getConfigKey());
		ensureScoreMappingCanChange(config.getConfigKey());
		config.setActive(false);
		systemConfigRepository.save(config);
		log.info("System config deactivated successfully. ID: {}", id);
	}

	@Override
	public void activateSystemConfig(Long id) {
		SystemConfig config = systemConfigRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("System config not found with ID: " + id));
		requireGenericConfigKey(config.getConfigKey());
		ensureScoreMappingCanChange(config.getConfigKey());
		config.setActive(true);
		systemConfigRepository.save(config);
		log.info("System config activated successfully. ID: {}", id);
	}

	@Override
	public void deleteSystemConfig(Long id) {
		log.info("Deleting system config ID: {}", id);

		SystemConfig config = systemConfigRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("System config not found with ID: " + id));
		requireGenericConfigKey(config.getConfigKey());
		ensureScoreMappingCanChange(config.getConfigKey());

		systemConfigRepository.delete(config);

		log.info("System config deleted successfully. ID: {}", id);
	}

	@Override
	public void proposeExecutiveAppraisalWeights(ExecutiveAppraisalWeightProposalDTO proposal, String username) {
		User proposer = requireAuthorizedConfigUser(username);
		validateProposal(proposal);
		String individualKey = ExecutiveAppraisalWeightKeys.individual(
				proposal.performanceYear(), proposal.designation());
		String corporateKey = ExecutiveAppraisalWeightKeys.corporate(
				proposal.performanceYear(), proposal.designation());
		String oldValue = currentWeightValue(individualKey, corporateKey);

		SystemConfig pendingIndividual = savePendingWeight(
				ExecutiveAppraisalWeightKeys.pending(individualKey), proposal.individualWeightPercent(), username);
		savePendingWeight(ExecutiveAppraisalWeightKeys.pending(corporateKey),
				proposal.corporateWeightPercent(), username);
		recordWeightAudit(proposer, AuditActionType.SUBMITTED, pendingIndividual.getId(),
				oldValue, proposalValue(proposal), "Executive appraisal weights submitted for approval.");
	}

	@Override
	public void approveExecutiveAppraisalWeights(ExecutiveAppraisalWeightProposalDTO proposal, String username) {
		User approver = requireAuthorizedConfigUser(username);
		validateProposalScope(proposal);
		String individualKey = ExecutiveAppraisalWeightKeys.individual(
				proposal.performanceYear(), proposal.designation());
		String corporateKey = ExecutiveAppraisalWeightKeys.corporate(
				proposal.performanceYear(), proposal.designation());
		SystemConfig pendingIndividual = getPendingWeight(ExecutiveAppraisalWeightKeys.pending(individualKey));
		SystemConfig pendingCorporate = getPendingWeight(ExecutiveAppraisalWeightKeys.pending(corporateKey));
		String proposer = pendingIndividual.getUpdatedBy() != null
				? pendingIndividual.getUpdatedBy() : pendingIndividual.getCreatedBy();
		if (proposer == null || proposer.equalsIgnoreCase(username)) {
			throw new AccessDeniedException("A different authorized user must approve the weight proposal.");
		}

		BigDecimal individual = parsePendingWeight(pendingIndividual);
		BigDecimal corporate = parsePendingWeight(pendingCorporate);
		if (individual.add(corporate).compareTo(ONE_HUNDRED) != 0) {
			throw new IllegalStateException("Approved executive appraisal weights must total 100 percent.");
		}
		if (individual.compareTo(proposal.individualWeightPercent()) != 0
				|| corporate.compareTo(proposal.corporateWeightPercent()) != 0) {
			throw new IllegalArgumentException("Approval values must match the pending weight proposal.");
		}
		ExecutiveAppraisalWeightProposalDTO approved = new ExecutiveAppraisalWeightProposalDTO(
				proposal.performanceYear(), proposal.designation(), individual, corporate);
		String oldValue = currentWeightValue(individualKey, corporateKey);
		SystemConfig approvedIndividual = saveApprovedWeight(individualKey, individual, username);
		saveApprovedWeight(corporateKey, corporate, username);
		systemConfigRepository.deleteAll(List.of(pendingIndividual, pendingCorporate));
		recordWeightAudit(approver, AuditActionType.APPROVED, approvedIndividual.getId(),
				oldValue, proposalValue(approved),
				"Executive appraisal weights proposed by " + proposer + " were approved and activated.");
	}

	@Override
	@Transactional(readOnly = true)
	public ExecutiveAppraisalWeightConfiguration getExecutiveAppraisalWeightConfiguration() {
		return validatedConfiguration(
				readWeight(ExecutiveAppraisalWeightKeys.INDIVIDUAL, DEFAULT_INDIVIDUAL_WEIGHT_PERCENT),
				readWeight(ExecutiveAppraisalWeightKeys.CORPORATE, DEFAULT_CORPORATE_WEIGHT_PERCENT));
	}

	@Override
	@Transactional(readOnly = true)
	public ExecutiveAppraisalWeightConfiguration getExecutiveAppraisalWeightConfiguration(
			Integer performanceYear, String designation) {
		if (performanceYear == null || designation == null || designation.isBlank()) {
			return getExecutiveAppraisalWeightConfiguration();
		}
		String individualKey = ExecutiveAppraisalWeightKeys.individual(performanceYear, designation);
		String corporateKey = ExecutiveAppraisalWeightKeys.corporate(performanceYear, designation);
		var individual = activeWeight(individualKey);
		var corporate = activeWeight(corporateKey);
		if (individual.isEmpty() && corporate.isEmpty()) {
			return getExecutiveAppraisalWeightConfiguration();
		}
		if (individual.isEmpty() || corporate.isEmpty()) {
			throw new IllegalStateException(
					"Both approved executive appraisal weights must be configured for the year and designation.");
		}
		return validatedConfiguration(parseWeight(individual.get()), parseWeight(corporate.get()));
	}

	@Override
	public void updateExecutiveAppraisalWeightConfiguration(
			BigDecimal individualWeightPercent, BigDecimal corporateWeightPercent, String username) {
		ExecutiveAppraisalWeightConfiguration updated =
				validatedUpdateConfiguration(individualWeightPercent, corporateWeightPercent);
		if (username == null || username.isBlank()) {
			throw new IllegalArgumentException("An authenticated user is required to update executive appraisal weights.");
		}
		User actor = userRepository.findByUsername(username)
				.orElseThrow(() -> new IllegalArgumentException("The signed-in user account could not be found."));
		String oldValue = currentWeightValue(
				ExecutiveAppraisalWeightKeys.INDIVIDUAL, ExecutiveAppraisalWeightKeys.CORPORATE);
		SystemConfig savedIndividual = saveGlobalWeight(
				ExecutiveAppraisalWeightKeys.INDIVIDUAL, updated.individualWeightPercent(), username);
		saveGlobalWeight(ExecutiveAppraisalWeightKeys.CORPORATE, updated.corporateWeightPercent(), username);
		String newValue = "individual=" + updated.individualWeightPercent().stripTrailingZeros().toPlainString()
				+ "; corporate=" + updated.corporateWeightPercent().stripTrailingZeros().toPlainString();
		recordWeightAudit(actor, AuditActionType.UPDATED, savedIndividual.getId(), oldValue, newValue,
				"Default executive final-rating weights were updated.");
	}

	private BigDecimal readWeight(String key, BigDecimal defaultValue) {
		return activeWeight(key).map(this::parseWeight).orElse(defaultValue);
	}

	private java.util.Optional<SystemConfig> activeWeight(String key) {
		return systemConfigRepository.findByConfigKey(key)
				.filter(config -> Boolean.TRUE.equals(config.getActive()));
	}

	private BigDecimal parseWeight(SystemConfig config) {
		try {
			BigDecimal value = new BigDecimal(config.getConfigValue());
			if (value.signum() < 0 || value.compareTo(ONE_HUNDRED) > 0) {
				throw new IllegalStateException("Executive appraisal weights must be between 0 and 100 percent.");
			}
			return value;
		} catch (NumberFormatException | NullPointerException e) {
			throw new IllegalStateException("Executive appraisal weight configuration is not a valid number.", e);
		}
	}

	private ExecutiveAppraisalWeightConfiguration validatedConfiguration(
			BigDecimal individual, BigDecimal corporate) {
		if (individual == null || corporate == null
				|| individual.signum() < 0 || individual.compareTo(ONE_HUNDRED) > 0
				|| corporate.signum() < 0 || corporate.compareTo(ONE_HUNDRED) > 0
				|| individual.add(corporate).compareTo(ONE_HUNDRED) != 0) {
			throw new IllegalStateException("Executive appraisal weights must each be between 0 and 100 and total 100 percent.");
		}
		return new ExecutiveAppraisalWeightConfiguration(individual, corporate);
	}

	private ExecutiveAppraisalWeightConfiguration validatedUpdateConfiguration(
			BigDecimal individual, BigDecimal corporate) {
		if (individual == null || corporate == null
				|| individual.signum() < 0 || individual.compareTo(ONE_HUNDRED) > 0
				|| corporate.signum() < 0 || corporate.compareTo(ONE_HUNDRED) > 0
				|| individual.add(corporate).compareTo(ONE_HUNDRED) != 0) {
			throw new IllegalArgumentException(
					"Executive appraisal weights must each be between 0 and 100 and total 100 percent.");
		}
		return new ExecutiveAppraisalWeightConfiguration(individual, corporate);
	}

	private SystemConfig saveGlobalWeight(String key, BigDecimal value, String username) {
		SystemConfig config = systemConfigRepository.findByConfigKey(key).orElseGet(SystemConfig::new);
		config.setConfigKey(key);
		config.setConfigValue(value.stripTrailingZeros().toPlainString());
		config.setDescription("Default executive final-rating weight configurable by an authorized role-menu user.");
		config.setConfigType("APPRAISAL");
		config.setIsEncrypted(false);
		config.setActive(true);
		if (config.getCreatedBy() == null) {
			config.setCreatedBy(username);
		}
		config.setUpdatedBy(username);
		return systemConfigRepository.save(config);
	}

	private void validateProposal(ExecutiveAppraisalWeightProposalDTO proposal) {
		validateProposalScope(proposal);
		if (proposal.individualWeightPercent() == null || proposal.corporateWeightPercent() == null
				|| proposal.individualWeightPercent().signum() < 0
				|| proposal.individualWeightPercent().compareTo(ONE_HUNDRED) > 0
				|| proposal.corporateWeightPercent().signum() < 0
				|| proposal.corporateWeightPercent().compareTo(ONE_HUNDRED) > 0
				|| proposal.individualWeightPercent().add(proposal.corporateWeightPercent())
						.compareTo(ONE_HUNDRED) != 0) {
			throw new IllegalArgumentException("Executive appraisal weights must each be between 0 and 100 and total 100 percent.");
		}
	}

	private void validateProposalScope(ExecutiveAppraisalWeightProposalDTO proposal) {
		if (proposal == null) {
			throw new IllegalArgumentException("An executive appraisal weight proposal is required.");
		}
		ExecutiveAppraisalWeightKeys.individual(proposal.performanceYear(), proposal.designation());
	}

	private User requireAuthorizedConfigUser(String username) {
		if (username == null || username.isBlank()) {
			throw new AccessDeniedException("An authenticated HR administrator is required.");
		}
		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new AccessDeniedException("An authenticated HR administrator is required."));
		boolean authorized = user.getUserRoles().stream()
				.map(userRole -> userRole.getRole().getRoleName())
				.filter(java.util.Objects::nonNull)
				.map(role -> role.trim().toUpperCase(Locale.ROOT).replaceFirst("^ROLE_", ""))
				.anyMatch(role -> List.of("ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR").contains(role));
		if (!authorized) {
			throw new AccessDeniedException("Only an authorized HR administrator can manage executive appraisal weights.");
		}
		return user;
	}

	private SystemConfig savePendingWeight(String key, BigDecimal value, String username) {
		SystemConfig config = systemConfigRepository.findByConfigKey(key).orElseGet(SystemConfig::new);
		config.setConfigKey(key);
		config.setConfigValue(value.stripTrailingZeros().toPlainString());
		config.setDescription("Pending executive appraisal weight proposal; approval is required before use.");
		config.setConfigType("APPRAISAL");
		config.setIsEncrypted(false);
		config.setActive(false);
		if (config.getCreatedBy() == null) {
			config.setCreatedBy(username);
		}
		config.setUpdatedBy(username);
		return systemConfigRepository.save(config);
	}

	private SystemConfig getPendingWeight(String key) {
		return systemConfigRepository.findByConfigKey(key)
				.orElseThrow(() -> new IllegalStateException("Both executive appraisal weights must be proposed before approval."));
	}

	private BigDecimal parsePendingWeight(SystemConfig config) {
		try {
			BigDecimal value = new BigDecimal(config.getConfigValue());
			if (value.signum() < 0 || value.compareTo(ONE_HUNDRED) > 0) {
				throw new IllegalStateException("Pending executive appraisal weight must be between 0 and 100 percent.");
			}
			return value;
		} catch (NumberFormatException e) {
			throw new IllegalStateException("Pending executive appraisal weight is not a valid number.", e);
		}
	}

	private SystemConfig saveApprovedWeight(String key, BigDecimal value, String username) {
		SystemConfig config = systemConfigRepository.findByConfigKey(key).orElseGet(SystemConfig::new);
		config.setConfigKey(key);
		config.setConfigValue(value.stripTrailingZeros().toPlainString());
		config.setDescription("Approved executive appraisal weight for the configured year and designation.");
		config.setConfigType("APPRAISAL");
		config.setIsEncrypted(false);
		config.setActive(true);
		if (config.getCreatedBy() == null) {
			config.setCreatedBy(username);
		}
		config.setUpdatedBy(username);
		return systemConfigRepository.save(config);
	}

	private String currentWeightValue(String individualKey, String corporateKey) {
		String individual = systemConfigRepository.findByConfigKey(individualKey)
				.filter(config -> Boolean.TRUE.equals(config.getActive()))
				.map(SystemConfig::getConfigValue).orElse("not configured");
		String corporate = systemConfigRepository.findByConfigKey(corporateKey)
				.filter(config -> Boolean.TRUE.equals(config.getActive()))
				.map(SystemConfig::getConfigValue).orElse("not configured");
		return "individual=" + individual + "; corporate=" + corporate;
	}

	private String proposalValue(ExecutiveAppraisalWeightProposalDTO proposal) {
		return "year=" + proposal.performanceYear() + "; designation="
				+ ExecutiveAppraisalWeightKeys.normalizeDesignation(proposal.designation())
				+ "; individual=" + proposal.individualWeightPercent().stripTrailingZeros().toPlainString()
				+ "; corporate=" + proposal.corporateWeightPercent().stripTrailingZeros().toPlainString();
	}

	private void recordWeightAudit(User actor, AuditActionType action, Long entityId,
			String oldValue, String newValue, String details) {
		auditLogService.createAuditLog(AuditLogDTO.builder()
				.logCode("AUD" + UUID.randomUUID().toString().replace("-", "").substring(0, 20))
				.userId(actor.getId())
				.username(actor.getUsername())
				.actionType(action)
				.entityType(AuditEntityType.APPRAISAL_CONFIGURATION)
				.entityId(entityId)
				.oldValue(oldValue)
				.newValue(newValue)
				.details(details)
				.build());
	}

	private void requireGenericConfigKey(String key) {
		if (ExecutiveAppraisalWeightKeys.isManagedKey(key)) {
			throw new IllegalArgumentException(
					"Executive appraisal weights must use their dedicated configuration workflow.");
		}
		if (Feedback360ThresholdConfigKeys.isManagedKey(key)) {
			throw new IllegalArgumentException("360 aggregate response thresholds are no longer used.");
		}
	}

	private boolean isManagedConfig(SystemConfig config) {
		String key = config.getConfigKey();
		return Feedback360ThresholdConfigKeys.isManagedKey(key)
				|| ExecutiveAppraisalWeightKeys.isManagedKey(key);
	}

	private void ensureScoreMappingCanChange(String key) {
		if (Feedback360ScoreMapping.isScoreMappingKey(key)
				&& feedbackAnswerRepository.existsByFeedback_FeedbackTypeIgnoreCase("360")) {
			throw new IllegalStateException(
					"360 response score mapping cannot be changed after 360 answers have been submitted.");
		}
	}
}
