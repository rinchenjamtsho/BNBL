package com.pms.system.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum FeedbackRespondentType {
	BOTH("Self and nominees"),
	SELF("Self rating"),
	NOMINEE("Nominee rating");

	private final String displayName;

	FeedbackRespondentType(String displayName) {
		this.displayName = displayName;
	}

	public String getDisplayName() {
		return displayName;
	}

	public boolean appliesTo(FeedbackRespondentType respondentType) {
		return this == BOTH || this == respondentType;
	}

	public static Optional<FeedbackRespondentType> fromStoredValue(String value) {
		if (value == null || value.isBlank()) {
			return Optional.of(BOTH);
		}
		try {
			return Optional.of(valueOf(value.trim().toUpperCase(Locale.ROOT)));
		} catch (IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	public static boolean contains(String value) {
		return value != null && Arrays.stream(values()).anyMatch(type -> type.name().equals(value));
	}
}
