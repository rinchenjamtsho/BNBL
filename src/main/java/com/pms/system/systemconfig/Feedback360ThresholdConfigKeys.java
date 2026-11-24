package com.pms.system.systemconfig;

import java.util.Set;

public final class Feedback360ThresholdConfigKeys {

	public static final String MINIMUM_RESPONSES = "feedback.360.minimum-aggregate-responses";
	public static final String APPROVED = MINIMUM_RESPONSES + ".approved";
	public static final String APPROVAL_REFERENCE = MINIMUM_RESPONSES + ".approval-reference";
	public static final String PENDING_MINIMUM_RESPONSES = MINIMUM_RESPONSES + ".pending";
	public static final String PENDING_APPROVAL_REFERENCE = APPROVAL_REFERENCE + ".pending";

	private static final Set<String> MANAGED_KEYS = Set.of(MINIMUM_RESPONSES, APPROVED, APPROVAL_REFERENCE,
			PENDING_MINIMUM_RESPONSES, PENDING_APPROVAL_REFERENCE);

	private Feedback360ThresholdConfigKeys() {
	}

	public static boolean isManagedKey(String key) {
		return key != null && MANAGED_KEYS.contains(key.toLowerCase(java.util.Locale.ROOT));
	}
}
