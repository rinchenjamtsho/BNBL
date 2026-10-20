package com.pms.system.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

import com.pms.system.pms.entity.Designation;

public enum FeedbackAppraiseeRole {
	SHARED("Shared across all roles"),
	CEO("CEO"),
	DIRECTOR("Director"),
	CHIEF("Chief"),
	BRANCH_MANAGER("Branch Manager");

	private final String displayName;

	FeedbackAppraiseeRole(String displayName) {
		this.displayName = displayName;
	}

	public String getDisplayName() {
		return displayName;
	}

	public static Optional<FeedbackAppraiseeRole> fromDesignation(Designation designation) {
		if (designation == null) {
			return Optional.empty();
		}
		String designationText = ((designation.getDesignationCode() == null ? ""
				: designation.getDesignationCode()) + " " + (designation.getDesignationName() == null ? ""
						: designation.getDesignationName()))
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
