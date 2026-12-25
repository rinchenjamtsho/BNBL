package com.pms.system.systemconfig;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.repository.SystemConfigRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class Feedback360PercentileConfigInitializer implements CommandLineRunner {

	private static final String LOWER_PERCENTILE_KEY = "feedback.360.percentile.lower";
	private static final String LEGACY_LOWER_PERCENTILE_DESCRIPTION =
			"Lower percentile boundary for annual 360 question-level quartile ratings.";
	private static final String LOWER_PERCENTILE_DESCRIPTION =
			"Lower percentile boundary for annual 360 question-level quartile ratings (default: 35).";

	private final SystemConfigRepository systemConfigRepository;

	@Override
	public void run(String... args) {
		List<SystemConfig> defaults = List.of(
				createConfig(LOWER_PERCENTILE_KEY, "35", LOWER_PERCENTILE_DESCRIPTION),
				createConfig("feedback.360.percentile.median", "50",
						"Median percentile boundary for annual 360 question-level quartile ratings."),
				createConfig("feedback.360.percentile.upper", "75",
						"Upper percentile boundary for annual 360 question-level quartile ratings."),
				createConfig(Feedback360ScoreMapping.ALMOST_ALWAYS_KEY, "12",
						"Numeric 360 score for Almost always (default: 12). Configure before collecting cycle responses."),
				createConfig(Feedback360ScoreMapping.OFTEN_KEY, "7",
						"Numeric 360 score for Often (default: 7). Configure before collecting cycle responses."),
				createConfig(Feedback360ScoreMapping.SOMETIMES_KEY, "4",
						"Numeric 360 score for Sometimes (default: 4). Configure before collecting cycle responses."),
				createConfig(Feedback360ScoreMapping.RARELY_KEY, "2",
						"Numeric 360 score for Rarely (default: 2). Configure before collecting cycle responses."),
				createConfig(Feedback360ScoreMapping.NEVER_KEY, "0",
						"Numeric 360 score for Never (default: 0). Configure before collecting cycle responses."));

		for (SystemConfig config : defaults) {
			var existingConfig = systemConfigRepository.findByConfigKey(config.getConfigKey());
			if (existingConfig.isEmpty()) {
				systemConfigRepository.save(config);
			} else if (isLegacyLowerPercentile(existingConfig.get())) {
				SystemConfig legacyConfig = existingConfig.get();
				legacyConfig.setConfigValue("35");
				legacyConfig.setDescription(LOWER_PERCENTILE_DESCRIPTION);
				systemConfigRepository.save(legacyConfig);
			}
		}
	}

	private boolean isLegacyLowerPercentile(SystemConfig config) {
		return LOWER_PERCENTILE_KEY.equals(config.getConfigKey())
				&& "25".equals(config.getConfigValue())
				&& LEGACY_LOWER_PERCENTILE_DESCRIPTION.equals(config.getDescription());
	}

	private SystemConfig createConfig(String key, String value, String description) {
		SystemConfig config = new SystemConfig();
		config.setConfigKey(key);
		config.setConfigValue(value);
		config.setDescription(description);
		config.setConfigType("FEEDBACK_360");
		config.setActive(true);
		config.setIsEncrypted(false);
		return config;
	}
}
