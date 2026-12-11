package com.pms.system.systemconfig.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.ExecutiveAppraisalWeightProposalDTO;
import com.pms.system.pms.dto.SystemConfigDTO;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.mapper.SystemConfigMapper;
import com.pms.system.pms.repository.SystemConfigRepository;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.systemconfig.ExecutiveAppraisalWeightKeys;
import com.pms.system.systemconfig.Feedback360ScoreMapping;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class SystemConfigExecutiveWeightApprovalTest {

	@Mock
	private SystemConfigRepository systemConfigRepository;
	@Mock
	private FeedbackAnswerRepository feedbackAnswerRepository;
	@Mock
	private SystemConfigMapper systemConfigMapper;
	@Mock
	private UserRepository userRepository;
	@Mock
	private AuditLogService auditLogService;

	@InjectMocks
	private SystemConfigServiceImpl service;

	@Test
	void preventsChanging360ScoreMappingAfterResponsesHaveBeenSubmitted() {
		SystemConfig config = new SystemConfig();
		config.setId(40L);
		config.setConfigKey(Feedback360ScoreMapping.OFTEN_KEY);
		config.setConfigValue("7");
		config.setActive(true);
		SystemConfigDTO update = new SystemConfigDTO();
		update.setId(40L);
		update.setConfigKey(Feedback360ScoreMapping.OFTEN_KEY);
		update.setConfigValue("8.5");
		update.setActive(true);
		when(systemConfigRepository.findById(40L)).thenReturn(Optional.of(config));
		when(feedbackAnswerRepository.existsByFeedback_FeedbackTypeIgnoreCase("360")).thenReturn(true);

		assertThrows(IllegalStateException.class, () -> service.updateSystemConfig(40L, update));
	}

	@Test
	void proposalIsStoredInactiveAndAudited() {
		ExecutiveAppraisalWeightProposalDTO proposal = proposal("Director", "55", "45");
		when(userRepository.findByUsername("maker")).thenReturn(Optional.of(user("maker", "HR_ADMIN")));
		when(systemConfigRepository.findByConfigKey(any(String.class))).thenReturn(Optional.empty());
		when(systemConfigRepository.save(any(SystemConfig.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		service.proposeExecutiveAppraisalWeights(proposal, "maker");

		ArgumentCaptor<SystemConfig> configs = ArgumentCaptor.forClass(SystemConfig.class);
		verify(systemConfigRepository, times(2)).save(configs.capture());
		assertFalse(configs.getAllValues().get(0).getActive());
		assertFalse(configs.getAllValues().get(1).getActive());
		assertEquals("55", configs.getAllValues().get(0).getConfigValue());
		assertEquals("45", configs.getAllValues().get(1).getConfigValue());
		assertTrue(configs.getAllValues().get(0).getConfigKey().endsWith(".pending"));

		ArgumentCaptor<AuditLogDTO> audit = ArgumentCaptor.forClass(AuditLogDTO.class);
		verify(auditLogService).createAuditLog(audit.capture());
		assertEquals(AuditActionType.SUBMITTED, audit.getValue().getActionType());
		assertEquals("maker", audit.getValue().getUsername());
	}

	@Test
	void approvalActivatesBothWeightsAndRequiresASecondHrAdministrator() {
		ExecutiveAppraisalWeightProposalDTO proposal = proposal("Director", "55", "45");
		String individualKey = ExecutiveAppraisalWeightKeys.individual(2026, "Director");
		String corporateKey = ExecutiveAppraisalWeightKeys.corporate(2026, "Director");
		SystemConfig pendingIndividual = pending(individualKey, "55", "maker");
		SystemConfig pendingCorporate = pending(corporateKey, "45", "maker");
		when(userRepository.findByUsername("approver")).thenReturn(Optional.of(user("approver", "CHIEF_HR")));
		when(userRepository.findByUsername("maker")).thenReturn(Optional.of(user("maker", "HR_ADMIN")));
		when(systemConfigRepository.findByConfigKey(ExecutiveAppraisalWeightKeys.pending(individualKey)))
				.thenReturn(Optional.of(pendingIndividual));
		when(systemConfigRepository.findByConfigKey(ExecutiveAppraisalWeightKeys.pending(corporateKey)))
				.thenReturn(Optional.of(pendingCorporate));
		when(systemConfigRepository.findByConfigKey(individualKey)).thenReturn(Optional.empty());
		when(systemConfigRepository.findByConfigKey(corporateKey)).thenReturn(Optional.empty());
		when(systemConfigRepository.save(any(SystemConfig.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		assertThrows(AccessDeniedException.class,
				() -> service.approveExecutiveAppraisalWeights(proposal, "maker"));
		service.approveExecutiveAppraisalWeights(proposal, "approver");

		ArgumentCaptor<SystemConfig> saved = ArgumentCaptor.forClass(SystemConfig.class);
		verify(systemConfigRepository, times(2)).save(saved.capture());
		assertTrue(saved.getAllValues().stream().allMatch(config -> Boolean.TRUE.equals(config.getActive())));
		assertEquals("approver", saved.getAllValues().get(0).getUpdatedBy());
		verify(systemConfigRepository).deleteAll(java.util.List.of(pendingIndividual, pendingCorporate));

		ArgumentCaptor<AuditLogDTO> audit = ArgumentCaptor.forClass(AuditLogDTO.class);
		verify(auditLogService).createAuditLog(audit.capture());
		assertEquals(AuditActionType.APPROVED, audit.getValue().getActionType());
		assertEquals("approver", audit.getValue().getUsername());
	}

	@Test
	void genericSystemConfigEditingCannotBypassWeightApproval() {
		SystemConfigDTO dto = new SystemConfigDTO();
		dto.setConfigKey(ExecutiveAppraisalWeightKeys.individual(2026, "Director"));
		dto.setConfigValue("60");

		assertThrows(IllegalArgumentException.class, () -> service.createSystemConfig(dto));
	}

	@Test
	void updatesDefaultWeightsThroughDedicatedConfigurationAndAuditsTheChange() {
		when(userRepository.findByUsername("menu-configured-user"))
				.thenReturn(Optional.of(user("menu-configured-user", "ROLE_CUSTOM_CONFIGURATOR")));
		when(systemConfigRepository.findByConfigKey(any(String.class))).thenReturn(Optional.empty());
		when(systemConfigRepository.save(any(SystemConfig.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		service.updateExecutiveAppraisalWeightConfiguration(
				new BigDecimal("72.5"), new BigDecimal("27.5"), "menu-configured-user");

		ArgumentCaptor<SystemConfig> savedConfigs = ArgumentCaptor.forClass(SystemConfig.class);
		verify(systemConfigRepository, times(2)).save(savedConfigs.capture());
		assertEquals("72.5", savedConfigs.getAllValues().get(0).getConfigValue());
		assertEquals("27.5", savedConfigs.getAllValues().get(1).getConfigValue());
		assertTrue(savedConfigs.getAllValues().stream().allMatch(config -> Boolean.TRUE.equals(config.getActive())));
		assertEquals("menu-configured-user", savedConfigs.getAllValues().get(0).getUpdatedBy());

		ArgumentCaptor<AuditLogDTO> audit = ArgumentCaptor.forClass(AuditLogDTO.class);
		verify(auditLogService).createAuditLog(audit.capture());
		assertEquals(AuditActionType.UPDATED, audit.getValue().getActionType());
		assertEquals("menu-configured-user", audit.getValue().getUsername());
	}

	@Test
	void rejectsDefaultWeightsThatDoNotTotalOneHundred() {
		assertThrows(IllegalArgumentException.class,
				() -> service.updateExecutiveAppraisalWeightConfiguration(
						new BigDecimal("70"), new BigDecimal("35"), "menu-configured-user"));

		verify(systemConfigRepository, org.mockito.Mockito.never()).save(any(SystemConfig.class));
	}

	@Test
	void appliesApprovedYearAndDesignationWeightsOverGlobalDefaults() {
		SystemConfig individual = new SystemConfig();
		individual.setConfigValue("55");
		individual.setActive(true);
		SystemConfig corporate = new SystemConfig();
		corporate.setConfigValue("45");
		corporate.setActive(true);
		when(systemConfigRepository.findByConfigKey(ExecutiveAppraisalWeightKeys.individual(2026, "Director")))
				.thenReturn(Optional.of(individual));
		when(systemConfigRepository.findByConfigKey(ExecutiveAppraisalWeightKeys.corporate(2026, "Director")))
				.thenReturn(Optional.of(corporate));

		var weights = service.getExecutiveAppraisalWeightConfiguration(2026, "Director");

		assertEquals(new BigDecimal("55"), weights.individualWeightPercent());
		assertEquals(new BigDecimal("45"), weights.corporateWeightPercent());
	}

	@Test
	void hidesManagedExecutiveWeightsFromTheGenericSystemConfigList() {
		SystemConfig globalIndividual = config(ExecutiveAppraisalWeightKeys.INDIVIDUAL, "60");
		SystemConfig scopedIndividual = config(ExecutiveAppraisalWeightKeys.individual(2026, "Director"), "55");
		SystemConfig unrelated = config("application.timezone", "Asia/Thimphu");
		SystemConfigDTO unrelatedDto = new SystemConfigDTO();
		when(systemConfigRepository.findAll()).thenReturn(List.of(globalIndividual, scopedIndividual, unrelated));
		when(systemConfigMapper.toDTO(unrelated)).thenReturn(unrelatedDto);

		assertEquals(List.of(unrelatedDto), service.getAllSystemConfigs());
	}

	private ExecutiveAppraisalWeightProposalDTO proposal(String designation, String individual, String corporate) {
		return new ExecutiveAppraisalWeightProposalDTO(2026, designation,
				new BigDecimal(individual), new BigDecimal(corporate));
	}

	private SystemConfig pending(String approvedKey, String value, String proposer) {
		SystemConfig config = new SystemConfig();
		config.setConfigKey(ExecutiveAppraisalWeightKeys.pending(approvedKey));
		config.setConfigValue(value);
		config.setActive(false);
		config.setCreatedBy(proposer);
		config.setUpdatedBy(proposer);
		return config;
	}

	private SystemConfig config(String key, String value) {
		SystemConfig config = new SystemConfig();
		config.setConfigKey(key);
		config.setConfigValue(value);
		config.setActive(true);
		return config;
	}

	private User user(String username, String roleName) {
		User user = new User();
		user.setId(7L);
		user.setUsername(username);
		Role role = new Role();
		role.setRoleName(roleName);
		user.addRole(role);
		return user;
	}
}
