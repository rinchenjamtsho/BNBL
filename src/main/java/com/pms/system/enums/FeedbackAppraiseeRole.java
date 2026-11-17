package com.pms.system.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum FeedbackAppraiseeRole {
	SHARED("Shared across all groups"),
	CEO("Authorized User - Group A"),
	DIRECTOR("Authorized User - Group A"),
	CHIEF("Authorized User - Group B"),
	BRANCH_MANAGER("Authorized User - Group B");

	private final String displayName;

	FeedbackAppraiseeRole(String displayName) {
		this.displayName = displayName;
	}

	public String getDisplayName() {
		return displayName;
	}

	public static Optional<FeedbackAppraiseeRole> fromDesignation(String designationCode, String designationName) {
		String designationText = ((designationCode == null ? "" : designationCode) + " "
				+ (designationName == null ? "" : designationName))
				.toUpperCase(Locale.ROOT).replace('_', ' ').replace('-', ' ');
		if (designationText.contains("CHIEF EXECUTIVE") || designationText.matches(".*\\bCEO\\b.*")) {
			return Optional.of(CEO);
		}
		if (designationText.contains("DIRECTOR")) {
			return Optional.of(DIRECTOR);
		}
		if (designationText.contains("BRANCH MANAGER")) {
			return Optional.of(BRANCH_MANAGER);
		}
		if (designationText.matches(".*\\bCHIEF\\b.*")) {
			return Optional.of(CHIEF);
		}
		return Optional.empty();
	}

	public static boolean contains(String role) {
		return role != null && Arrays.stream(values()).anyMatch(value -> value.name().equals(role));
	}
}
