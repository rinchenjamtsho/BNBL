package com.pms.system.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum FeedbackQuestionCategory {
	LEADERSHIP("Leadership"),
	ADAPTABILITY("Adaptability"),
	COLLABORATION("Collaboration"),
	STAKEHOLDER_ENGAGEMENT("Stakeholder Engagement");

	private final String displayName;

	FeedbackQuestionCategory(String displayName) {
		this.displayName = displayName;
	}

	public String getDisplayName() {
		return displayName;
	}

	public static Optional<FeedbackQuestionCategory> fromStoredValue(String category) {
		if (category == null || category.isBlank()) {
			return Optional.empty();
		}
		String normalized = category.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
		return Arrays.stream(values())
				.filter(value -> value.name().equals(normalized) || value.displayName.toUpperCase(Locale.ROOT).replace(' ', '_').equals(normalized))
				.findFirst();
	}
}
