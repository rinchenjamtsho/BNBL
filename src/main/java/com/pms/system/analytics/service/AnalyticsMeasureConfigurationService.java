package com.pms.system.analytics.service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.repository.SystemConfigRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.entity.UserRoles;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsMeasureConfigurationService {

	private static final String CONFIG_TYPE = "ANALYTICS_MEASURE";
	private static final String CONFIG_KEY_PREFIX = "analytics.measure.";
	private static final int MAX_LABEL_LENGTH = 80;

	private final SystemConfigRepository systemConfigRepository;
	private final UserRepository userRepository;

	public List<MeasureOption> activeOptions() {
		List<MeasureOption> options = settings().stream()
				.filter(MeasureSetting::enabled)
				.map(setting -> new MeasureOption(setting.key(), setting.label()))
				.toList();
		if (options.isEmpty()) {
			throw new IllegalStateException("At least one approved analytics measure must be enabled.");
		}
		return options;
	}

	public List<MeasureSetting> settingsForManager(String username) {
		requireManager(username);
		return settings();
	}

	public boolean canManage(User user) {
		return user != null && user.getUserRoles() != null
				&& user.getUserRoles().stream()
						.filter(Objects::nonNull)
						.map(UserRoles::getRole)
						.filter(Objects::nonNull)
						.map(Role::getRoleName)
						.filter(Objects::nonNull)
						.map(AnalyticsMeasureConfigurationService::normalizeRole)
						.anyMatch(role -> role.equals("admin") || role.equals("hr admin")
								|| role.equals("hr administrator") || role.equals("chief hr"));
	}

	public boolean canManage(String username) {
		return username != null && userRepository.findByUsername(username)
				.map(this::canManage)
				.orElse(false);
	}

	@Transactional
	public void save(String username, List<MeasureSettingUpdate> updates) {
		requireManager(username);
		if (updates == null || updates.size() != AnalyticsMeasure.values().length) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Submit one configuration for each approved analytics measure.");
		}

		Map<AnalyticsMeasure, MeasureSettingUpdate> updatesByMeasure = new EnumMap<>(AnalyticsMeasure.class);
		for (MeasureSettingUpdate update : updates) {
			AnalyticsMeasure measure = parseMeasure(update == null ? null : update.key());
			if (updatesByMeasure.putIfAbsent(measure, update) != null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Each approved analytics measure can be configured only once.");
			}
			validateLabel(update.label());
		}
		if (updatesByMeasure.size() != AnalyticsMeasure.values().length
				|| updatesByMeasure.values().stream().noneMatch(MeasureSettingUpdate::enabled)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Keep at least one approved analytics measure enabled.");
		}

		Map<String, SystemConfig> existingConfigs = systemConfigRepository
				.findByConfigTypeOrderByConfigKeyAsc(CONFIG_TYPE).stream()
				.collect(java.util.stream.Collectors.toMap(SystemConfig::getConfigKey,
						config -> config, (first, second) -> first));
		List<SystemConfig> changedConfigs = new ArrayList<>();
		for (AnalyticsMeasure measure : AnalyticsMeasure.values()) {
			MeasureSettingUpdate update = updatesByMeasure.get(measure);
			String configKey = configKey(measure);
			SystemConfig config = existingConfigs.get(configKey);
			if (config == null) {
				config = new SystemConfig();
				config.setConfigKey(configKey);
				config.setConfigType(CONFIG_TYPE);
				config.setDescription("Approved analytics measure display settings.");
				config.setCreatedBy(username);
			}
			config.setConfigValue(update.label().trim());
			config.setActive(update.enabled());
			config.setUpdatedBy(username);
			changedConfigs.add(config);
		}
		systemConfigRepository.saveAll(changedConfigs);
	}

	private List<MeasureSetting> settings() {
		Map<String, SystemConfig> configs = systemConfigRepository
				.findByConfigTypeOrderByConfigKeyAsc(CONFIG_TYPE).stream()
				.collect(java.util.stream.Collectors.toMap(SystemConfig::getConfigKey,
						config -> config, (first, second) -> first));
		return java.util.Arrays.stream(AnalyticsMeasure.values())
				.map(measure -> {
					SystemConfig config = configs.get(configKey(measure));
					String label = config == null || config.getConfigValue() == null
							|| config.getConfigValue().isBlank()
									? measure.defaultLabel() : config.getConfigValue().trim();
					boolean enabled = config == null
							? measure.enabledByDefault() : Boolean.TRUE.equals(config.getActive());
					return new MeasureSetting(measure.name(), measure.defaultLabel(), label, enabled,
							measure.enabledByDefault());
				})
				.toList();
	}

	private void requireManager(String username) {
		if (username == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
					"Sign in to configure analytics measures.");
		}
		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
						"User account not found."));
		if (!canManage(user)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only HR administrators can configure approved analytics measures.");
		}
	}

	private static AnalyticsMeasure parseMeasure(String key) {
		if (key == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Every configured analytics measure must have a key.");
		}
		try {
			return AnalyticsMeasure.valueOf(key.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Only approved analytics measures can be configured.", exception);
		}
	}

	private static void validateLabel(String label) {
		if (label == null || label.isBlank() || label.trim().length() > MAX_LABEL_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Measure labels must contain 1 to 80 characters.");
		}
	}

	private static String configKey(AnalyticsMeasure measure) {
		return CONFIG_KEY_PREFIX + measure.name().toLowerCase(Locale.ROOT);
	}

	private static String normalizeRole(String role) {
		String normalized = role.trim().replace('_', ' ').replace('-', ' ').replaceAll("\\s+", " ")
				.toLowerCase(Locale.ROOT);
		return normalized.startsWith("role ") ? normalized.substring("role ".length()) : normalized;
	}

	public record MeasureOption(String key, String label) {
	}

	public record MeasureSetting(String key, String defaultLabel, String label, boolean enabled,
			boolean defaultEnabled) {
	}

	public record MeasureSettingUpdate(String key, String label, boolean enabled) {
	}
}
