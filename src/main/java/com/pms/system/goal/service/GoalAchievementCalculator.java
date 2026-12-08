package com.pms.system.goal.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class GoalAchievementCalculator {

	private GoalAchievementCalculator() {
	}

	public static BigDecimal calculatePercentage(String target, String actual) {
		BigDecimal targetValue = parseNumericResult(target);
		BigDecimal actualValue = parseNumericResult(actual);
		if (targetValue == null || actualValue == null || targetValue.signum() == 0) {
			return null;
		}
		return actualValue.multiply(BigDecimal.valueOf(100))
				.divide(targetValue, 2, RoundingMode.HALF_UP);
	}

	public static BigDecimal parseNumericResult(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String numericValue = value.trim();
		if (numericValue.endsWith("%")) {
			numericValue = numericValue.substring(0, numericValue.length() - 1).trim();
		}
		if (!numericValue.matches("[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)")) {
			return null;
		}
		return new BigDecimal(numericValue);
	}
}
