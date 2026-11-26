package com.pms.system.designation;

import java.util.Locale;

import com.pms.system.pms.dto.DesignationDTO;

public final class DesignationTitleKey {

	public static final String SELECTOR_PREFIX = "TITLE:";

	private DesignationTitleKey() {
	}

	public static String normalize(String value) {
		return value == null ? "" : value.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
	}

	public static String label(DesignationDTO designation) {
		if (designation.getDesignationName() != null && !designation.getDesignationName().isBlank()) {
			return designation.getDesignationName().trim();
		}
		return designation.getDesignationCode() == null ? "" : designation.getDesignationCode().trim();
	}

	public static String selector(String title) {
		return SELECTOR_PREFIX + normalize(title);
	}

	public static boolean isSelector(String value) {
		return value != null && value.regionMatches(true, 0, SELECTOR_PREFIX, 0, SELECTOR_PREFIX.length());
	}

	public static String keyFromSelector(String value) {
		return isSelector(value) ? normalize(value.substring(SELECTOR_PREFIX.length())) : "";
	}
}
