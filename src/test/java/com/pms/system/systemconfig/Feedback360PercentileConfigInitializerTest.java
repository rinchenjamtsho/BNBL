package com.pms.system.systemconfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.repository.SystemConfigRepository;

class Feedback360PercentileConfigInitializerTest {

	@Test
	void seedsOnlyQuartileBoundaries() {
		SystemConfigRepository repository = mock(SystemConfigRepository.class);
		List<SystemConfig> savedConfigs = new ArrayList<>();
		when(repository.findByConfigKey(anyString())).thenReturn(Optional.empty());
		when(repository.save(any(SystemConfig.class))).thenAnswer(invocation -> {
			SystemConfig config = invocation.getArgument(0);
			savedConfigs.add(config);
			return config;
		});

		new Feedback360PercentileConfigInitializer(repository).run();

		assertEquals(List.of("feedback.360.percentile.lower", "feedback.360.percentile.median",
				"feedback.360.percentile.upper"),
				savedConfigs.stream().map(SystemConfig::getConfigKey).toList());
		assertEquals("35", savedConfigs.get(0).getConfigValue());
		assertEquals("50", savedConfigs.get(1).getConfigValue());
		assertEquals("75", savedConfigs.get(2).getConfigValue());
		verify(repository).save(savedConfigs.get(2));
	}

	@Test
	void migratesTheOldDefaultButPreservesCustomizedLowerThreshold() {
		SystemConfigRepository repository = mock(SystemConfigRepository.class);
		SystemConfig legacyLower = config("feedback.360.percentile.lower", "25",
				"Lower percentile boundary for annual 360 question-level quartile ratings.");
		SystemConfig customizedLower = config("feedback.360.percentile.lower", "25",
				"Lower percentile boundary for annual 360 question-level quartile ratings (default: 35).");
		when(repository.findByConfigKey(anyString())).thenAnswer(invocation -> {
			String key = invocation.getArgument(0);
			return "feedback.360.percentile.lower".equals(key) ? Optional.of(legacyLower) : Optional.empty();
		});
		when(repository.save(any(SystemConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));

		new Feedback360PercentileConfigInitializer(repository).run();

		assertEquals("35", legacyLower.getConfigValue());

		SystemConfigRepository customizedRepository = mock(SystemConfigRepository.class);
		when(customizedRepository.findByConfigKey(anyString())).thenAnswer(invocation -> {
			String key = invocation.getArgument(0);
			return "feedback.360.percentile.lower".equals(key) ? Optional.of(customizedLower) : Optional.empty();
		});
		when(customizedRepository.save(any(SystemConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));

		new Feedback360PercentileConfigInitializer(customizedRepository).run();

		assertEquals("25", customizedLower.getConfigValue());
	}

	private SystemConfig config(String key, String value, String description) {
		SystemConfig config = new SystemConfig();
		config.setConfigKey(key);
		config.setConfigValue(value);
		config.setDescription(description);
		return config;
	}
}
