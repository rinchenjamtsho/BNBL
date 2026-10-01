package com.pms.system.enums;

public enum CheckInType {

	SCHEDULED("Scheduled Feedback"), AD_HOC("Ad-hoc Feedback");

	private final String label;

	CheckInType(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}
