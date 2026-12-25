package com.pms.system.analytics.service;

public enum AnalyticsMeasure {
	COUNT("Released appraisal count", true),
	SUM("Sum of released final ratings", true),
	AVERAGE("Average released final rating", true),
	DISTRIBUTION("Released appraisal rating distribution", true),
	GOAL_COMPLETION_AVERAGE("Average goal completion", false),
	GOAL_COUNT("Goal count", false),
	FEEDBACK_COUNT("Non-anonymous feedback count", false);

	private final String defaultLabel;
	private final boolean enabledByDefault;

	AnalyticsMeasure(String defaultLabel, boolean enabledByDefault) {
		this.defaultLabel = defaultLabel;
		this.enabledByDefault = enabledByDefault;
	}

	public String defaultLabel() {
		return defaultLabel;
	}

	public boolean enabledByDefault() {
		return enabledByDefault;
	}
}
