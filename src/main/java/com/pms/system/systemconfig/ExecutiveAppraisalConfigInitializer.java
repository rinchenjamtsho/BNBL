package com.pms.system.systemconfig;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.repository.SystemConfigRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ExecutiveAppraisalConfigInitializer implements CommandLineRunner {

	private final SystemConfigRepository systemConfigRepository;

	@Override
	public void run(String... args) {
		List<SystemConfig> defaults = List.of(
				createConfig("appraisal.executive.individual-weight-percent", "60",
						"Percentage weight for the individual goalsheet score in executive final ratings."),
				createConfig("appraisal.executive.corporate-weight-percent", "40",
						"Percentage weight for the corporate scorecard score in executive final ratings."));

		for (SystemConfig config : defaults) {
			if (systemConfigRepository.findByConfigKey(config.getConfigKey()).isEmpty()) {
				systemConfigRepository.save(config);
			}
		}
	}

	private SystemConfig createConfig(String key, String value, String description) {
		SystemConfig config = new SystemConfig();
		config.setConfigKey(key);
		config.setConfigValue(value);
		config.setDescription(description);
		config.setConfigType("APPRAISAL");
		config.setActive(true);
		config.setIsEncrypted(false);
		return config;
	}
}
