package com.pms.system.systemconfig;

import java.math.BigDecimal;
import java.util.Set;

import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.repository.SystemConfigRepository;

public record Feedback360ScoreMapping(
		BigDecimal almostAlways,
		BigDecimal often,
		BigDecimal sometimes,
		BigDecimal rarely,
		BigDecimal never) {

	public static final String ALMOST_ALWAYS_KEY = "feedback.360.score.almost-always";
	public static final String OFTEN_KEY = "feedback.360.score.often";
	public static final String SOMETIMES_KEY = "feedback.360.score.sometimes";
	public static final String RARELY_KEY = "feedback.360.score.rarely";
	public static final String NEVER_KEY = "feedback.360.score.never";
	private static final Set<String> CONFIG_KEYS = Set.of(
			ALMOST_ALWAYS_KEY, OFTEN_KEY, SOMETIMES_KEY, RARELY_KEY, NEVER_KEY);

	public Feedback360ScoreMapping {
		if (almostAlways == null || often == null || sometimes == null || rarely == null || never == null
				|| almostAlways.signum() <= 0 || often.signum() < 0 || sometimes.signum() < 0
				|| rarely.signum() < 0 || never.signum() < 0
				|| almostAlways.compareTo(often) <= 0 || often.compareTo(sometimes) <= 0
				|| sometimes.compareTo(rarely) <= 0 || rarely.compareTo(never) <= 0) {
			throw new IllegalStateException(
					"360 response scores must be non-negative and strictly descending from Almost always to Never.");
		}
	}

	public static Feedback360ScoreMapping defaults() {
		return new Feedback360ScoreMapping(
				BigDecimal.valueOf(12), BigDecimal.valueOf(7), BigDecimal.valueOf(4),
				BigDecimal.valueOf(2), BigDecimal.ZERO);
	}

	public static boolean isScoreMappingKey(String key) {
		return key != null && CONFIG_KEYS.contains(key.toLowerCase(java.util.Locale.ROOT));
	}

	public static Feedback360ScoreMapping load(SystemConfigRepository repository) {
		Feedback360ScoreMapping defaults = defaults();
		return new Feedback360ScoreMapping(
				read(repository, ALMOST_ALWAYS_KEY, defaults.almostAlways()),
				read(repository, OFTEN_KEY, defaults.often()),
				read(repository, SOMETIMES_KEY, defaults.sometimes()),
				read(repository, RARELY_KEY, defaults.rarely()),
				read(repository, NEVER_KEY, defaults.never()));
	}

	public BigDecimal scoreForRating(BigDecimal rating) {
		if (rating == null) {
			return null;
		}
		BigDecimal normalized = rating.stripTrailingZeros();
		if (normalized.compareTo(BigDecimal.ONE) == 0) {
			return almostAlways;
		}
		if (normalized.compareTo(BigDecimal.valueOf(2)) == 0) {
			return often;
		}
		if (normalized.compareTo(BigDecimal.valueOf(3)) == 0) {
			return sometimes;
		}
		if (normalized.compareTo(BigDecimal.valueOf(4)) == 0) {
			return rarely;
		}
		if (normalized.compareTo(BigDecimal.valueOf(5)) == 0) {
			return never;
		}
		return rating;
	}

	public boolean isTopBoxScore(BigDecimal score) {
		return score != null && (score.compareTo(almostAlways) == 0 || score.compareTo(often) == 0);
	}

	public BigDecimal maximumScore() {
		return almostAlways;
	}

	private static BigDecimal read(
			SystemConfigRepository repository,
			String key,
			BigDecimal defaultValue) {
		SystemConfig config = repository.findByConfigKey(key).orElse(null);
		if (config == null) {
			return defaultValue;
		}
		if (!Boolean.TRUE.equals(config.getActive())) {
			throw new IllegalStateException("Activate the 360 response score configuration " + key + ".");
		}
		try {
			return new BigDecimal(config.getConfigValue().trim());
		} catch (NullPointerException | NumberFormatException e) {
			throw new IllegalStateException("The 360 response score configuration " + key + " is not a valid number.",
					e);
		}
	}
}
