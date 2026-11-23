package com.pms.system.analytics.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.repository.SystemConfigRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AnalyticsMeasureConfigurationServiceTest {

	@Mock
	private SystemConfigRepository systemConfigRepository;
	@Mock
	private UserRepository userRepository;

	@InjectMocks
	private AnalyticsMeasureConfigurationService service;

	@Test
	void onlyBuiltInCoreMeasuresAreEnabledByDefault() {
		when(userRepository.findByUsername("hr")).thenReturn(Optional.of(userWithRole("ROLE_HR_ADMIN")));
		when(systemConfigRepository.findByConfigTypeOrderByConfigKeyAsc("ANALYTICS_MEASURE"))
				.thenReturn(List.of());

		List<AnalyticsMeasureConfigurationService.MeasureSetting> settings = service.settingsForManager("hr");

		assertEquals(4, settings.stream().filter(AnalyticsMeasureConfigurationService.MeasureSetting::enabled).count());
		assertFalse(settings.stream().filter(setting -> setting.key().equals("GOAL_COUNT"))
				.findFirst().orElseThrow().enabled());
		assertEquals(4, service.activeOptions().size());
	}

	@Test
	void hrCanPersistLabelsAndEnableAnApprovedAdditionalMeasure() {
		when(userRepository.findByUsername("hr")).thenReturn(Optional.of(userWithRole("ROLE_HR_ADMIN")));
		when(systemConfigRepository.findByConfigTypeOrderByConfigKeyAsc("ANALYTICS_MEASURE"))
				.thenReturn(List.of());
		List<AnalyticsMeasureConfigurationService.MeasureSettingUpdate> updates =
				new ArrayList<>(defaultUpdates());
		updates.replaceAll(update -> update.key().equals("AVERAGE")
				? new AnalyticsMeasureConfigurationService.MeasureSettingUpdate(
						update.key(), "Appraisal mean", update.enabled())
				: update.key().equals("GOAL_COUNT")
						? new AnalyticsMeasureConfigurationService.MeasureSettingUpdate(
								update.key(), update.label(), true)
						: update);

		service.save("hr", updates);

		ArgumentCaptor<Iterable<SystemConfig>> configs = ArgumentCaptor.forClass(Iterable.class);
		verify(systemConfigRepository).saveAll(configs.capture());
		List<SystemConfig> saved = new ArrayList<>();
		configs.getValue().forEach(saved::add);
		assertEquals(AnalyticsMeasure.values().length, saved.size());
		SystemConfig average = saved.stream()
				.filter(config -> config.getConfigKey().equals("analytics.measure.average"))
				.findFirst().orElseThrow();
		assertEquals("Appraisal mean", average.getConfigValue());
		SystemConfig goalCount = saved.stream()
				.filter(config -> config.getConfigKey().equals("analytics.measure.goal_count"))
				.findFirst().orElseThrow();
		assertTrue(goalCount.getActive());
	}

	@Test
	void nonHrUsersCannotChangeMeasureConfiguration() {
		when(userRepository.findByUsername("analyst")).thenReturn(Optional.of(userWithRole("USER")));

		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> service.save("analyst", defaultUpdates()));

		assertEquals(HttpStatus.FORBIDDEN, denied.getStatusCode());
		verify(systemConfigRepository, never()).saveAll(org.mockito.ArgumentMatchers.any());
	}

	@Test
	void configurationCannotDisableEveryApprovedMeasure() {
		when(userRepository.findByUsername("hr")).thenReturn(Optional.of(userWithRole("HR_ADMIN")));
		List<AnalyticsMeasureConfigurationService.MeasureSettingUpdate> updates = defaultUpdates().stream()
				.map(update -> new AnalyticsMeasureConfigurationService.MeasureSettingUpdate(
						update.key(), update.label(), false))
				.toList();

		ResponseStatusException invalid = assertThrows(ResponseStatusException.class,
				() -> service.save("hr", updates));

		assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode());
		verify(systemConfigRepository, never()).saveAll(org.mockito.ArgumentMatchers.any());
	}

	private static List<AnalyticsMeasureConfigurationService.MeasureSettingUpdate> defaultUpdates() {
		return java.util.Arrays.stream(AnalyticsMeasure.values())
				.map(measure -> new AnalyticsMeasureConfigurationService.MeasureSettingUpdate(
						measure.name(), measure.defaultLabel(), measure.enabledByDefault()))
				.toList();
	}

	private static User userWithRole(String roleName) {
		User user = new User();
		user.setUsername("user");
		Role role = new Role();
		role.setRoleName(roleName);
		user.addRole(role);
		return user;
	}
}
