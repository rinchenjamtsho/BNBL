package com.pms.system.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

import com.pms.system.pms.entity.EmployeeGroup;

public enum PerformanceGroup {

	A("GROUP_A", "Group A"),
	B("GROUP_B", "Group B"),
	C("GROUP_C", "Group C"),
	D("GROUP_D", "Group D");

	private final String code;
	private final String name;

	PerformanceGroup(String code, String name) {
		this.code = code;
		this.name = name;
	}

	public String getCode() {
		return code;
	}

	public String getName() {
		return name;
	}

	public static Optional<PerformanceGroup> from(EmployeeGroup group) {
		if (group == null) {
			return Optional.empty();
		}
		String code = normalize(group.getGroupCode());
		String name = normalize(group.getGroupName());
		return Arrays.stream(values()).filter(candidate ->
				code.equals(candidate.code) || code.equals(candidate.name.toUpperCase(Locale.ROOT))
						|| code.equals(candidate.name.substring("Group ".length()))
						|| name.equals(candidate.name.toUpperCase(Locale.ROOT))
						|| name.equals(candidate.name.substring("Group ".length())))
				.findFirst();
	}

	private static String normalize(String value) {
		return value == null ? "" : value.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
	}
}
