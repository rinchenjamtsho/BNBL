package com.pms.system.goalsheet;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

import com.pms.system.pms.entity.Employee;

public enum ExecutiveGoalSheetRole {
	CHIEF("Chief"),
	DIRECTOR("Director"),
	CEO("CEO");

	private final String displayName;

	ExecutiveGoalSheetRole(String displayName) {
		this.displayName = displayName;
	}

	public String getDisplayName() {
		return displayName;
	}

	public static Optional<ExecutiveGoalSheetRole> fromEmployee(Employee employee) {
		if (employee == null) {
			return Optional.empty();
		}
		return fromDesignation((employee.getPositionJobTitle() == null ? "" : employee.getPositionJobTitle())
				+ " " + (employee.getDesignationCode() == null ? "" : employee.getDesignationCode()));
	}

	public static Optional<ExecutiveGoalSheetRole> fromDesignation(String designation) {
		String normalized = designation == null ? "" : designation.toLowerCase(Locale.ROOT);
		if (normalized.contains("ceo") || normalized.contains("chief executive")) {
			return Optional.of(CEO);
		}
		if (normalized.contains("director")) {
			return Optional.of(DIRECTOR);
		}
		if (normalized.contains("chief")) {
			return Optional.of(CHIEF);
		}
		return Optional.empty();
	}

	public static Optional<ExecutiveGoalSheetRole> fromValue(String value) {
		if (value == null || value.isBlank()) {
			return Optional.empty();
		}
		return Arrays.stream(values())
				.filter(role -> role.name().equalsIgnoreCase(value.trim()))
				.findFirst();
	}

	public static Optional<ExecutiveGoalSheetRole> fromRoleName(String roleName) {
		if (roleName == null || roleName.isBlank()) {
			return Optional.empty();
		}
		String normalized = roleName.trim().toUpperCase(Locale.ROOT)
				.replaceFirst("^ROLE_", "")
				.replaceAll("[\\s-]+", "_");
		return switch (normalized) {
			case "DIRECTOR", "VERTICAL_DIRECTOR" -> Optional.of(DIRECTOR);
			case "CEO", "CHIEF_EXECUTIVE_OFFICER" -> Optional.of(CEO);
			default -> normalized.equals("CHIEF") || normalized.startsWith("CHIEF_")
					? Optional.of(CHIEF)
					: Optional.empty();
		};
	}
}