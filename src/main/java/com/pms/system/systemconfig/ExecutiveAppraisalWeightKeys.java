package com.pms.system.systemconfig;

import java.util.Locale;

public final class ExecutiveAppraisalWeightKeys {

	public static final String INDIVIDUAL = "appraisal.executive.individual-weight-percent";
	public static final String CORPORATE = "appraisal.executive.corporate-weight-percent";

	private ExecutiveAppraisalWeightKeys() {
	}

	public static String individual(Integer year, String designation) {
		return scoped(INDIVIDUAL, year, designation);
	}

	public static String corporate(Integer year, String designation) {
		return scoped(CORPORATE, year, designation);
	}

	public static String pending(String approvedKey) {
		return approvedKey + ".pending";
	}

	public static boolean isManagedKey(String key) {
		return isScopedOrPending(INDIVIDUAL, key) || isScopedOrPending(CORPORATE, key);
	}

	public static String normalizeDesignation(String designation) {
		if (designation == null || designation.isBlank()) {
			throw new IllegalArgumentException("Designation is required for appraisal weight configuration.");
		}
		String normalized = designation.trim().toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9]+", "-")
				.strip();
		while (normalized.startsWith("-")) {
			normalized = normalized.substring(1);
		}
		while (normalized.endsWith("-")) {
			normalized = normalized.substring(0, normalized.length() - 1);
		}
		if (normalized.isEmpty()) {
			throw new IllegalArgumentException("Designation must contain letters or numbers.");
		}
		return normalized;
	}

	private static String scoped(String prefix, Integer year, String designation) {
		if (year == null || year < 2000 || year > 9999) {
			throw new IllegalArgumentException("Performance year must be between 2000 and 9999.");
		}
		String key = prefix + "." + year + "." + normalizeDesignation(designation);
		if (key.length() + ".pending".length() > 100) {
			throw new IllegalArgumentException("The normalized designation is too long for a configuration key.");
		}
		return key;
	}

	private static boolean isScopedOrPending(String prefix, String key) {
		if (prefix.equals(key)) {
			return true;
		}
		if (key == null || !key.startsWith(prefix + ".")) {
			return false;
		}
		String suffix = key.substring(prefix.length() + 1);
		if (suffix.endsWith(".pending")) {
			suffix = suffix.substring(0, suffix.length() - ".pending".length());
		}
		int separatorIndex = suffix.indexOf('.');
		if (separatorIndex != 4 || suffix.length() == separatorIndex + 1) {
			return false;
		}
		String year = suffix.substring(0, separatorIndex);
		String designation = suffix.substring(separatorIndex + 1);
		if (!year.chars().allMatch(Character::isDigit)) {
			return false;
		}
		if (designation.startsWith("-") || designation.endsWith("-") || designation.contains("--")) {
			return false;
		}
		return designation.chars().allMatch(character ->
				(character >= 'a' && character <= 'z')
						|| (character >= '0' && character <= '9')
						|| character == '-');
	}
}
