package com.pms.system.goalsheet;

import java.util.Locale;

public final class GoalAppraiserEligibility {

	private GoalAppraiserEligibility() {
	}

	public static boolean isEligible(String appraiserDesignation, String subjectDesignation) {
		String appraiserRole = roleCategory(appraiserDesignation);
		return appraiserRole != null && !appraiserRole.equals(roleCategory(subjectDesignation));
	}

	public static boolean requiresAssignedAppraiser(String designation) {
		return roleCategory(designation) != null;
	}

	public static boolean isExecutive(String designation) {
		String role = roleCategory(designation);
		return "ceo".equals(role) || "director".equals(role);
	}

	public static boolean isFinalRatingEligible(String designation) {
		String role = roleCategory(designation);
		return "ceo".equals(role) || "director".equals(role) || "chief".equals(role);
	}

	private static String roleCategory(String designation) {
		if (designation == null || designation.isBlank()) {
			return null;
		}
		String normalized = designation.toLowerCase(Locale.ROOT);
		if (normalized.contains("ceo") || normalized.contains("chief executive")) {
			return "ceo";
		}
		if (normalized.contains("director")) {
			return "director";
		}
		if (normalized.contains("osm")) {
			return "osm";
		}
		if (normalized.contains("chief")) {
			return "chief";
		}
		return null;
	}
}
