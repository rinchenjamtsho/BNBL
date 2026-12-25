package com.pms.system.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum FeedbackAppraiseeRole {
	SHARED("Shared across all groups"),
	GROUP_A("Group A"),
	GROUP_B("Group B");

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
			return Optional.of(GROUP_A);
		}
		if (designationText.contains("DIRECTOR")) {
			return Optional.of(GROUP_A);
		}
		if (designationText.contains("BRANCH MANAGER")) {
			return Optional.of(GROUP_B);
		}
		if (designationText.matches(".*\\bCHIEF\\b.*")) {
			return Optional.of(GROUP_B);
		}
		return Optional.empty();
	}

	public static Optional<FeedbackAppraiseeRole> fromStoredValue(String role) {
		if (role == null || role.isBlank()) {
			return Optional.empty();
		}
		return switch (role.trim().toUpperCase(Locale.ROOT)) {
			case "SHARED" -> Optional.of(SHARED);
			case "GROUP_A", "CEO", "DIRECTOR" -> Optional.of(GROUP_A);
			case "GROUP_B", "CHIEF", "BRANCH_MANAGER" -> Optional.of(GROUP_B);
			default -> Optional.empty();
		};
	}

	public static boolean contains(String role) {
		return role != null && Arrays.stream(values()).anyMatch(value -> value.name().equals(role));
	}
}
