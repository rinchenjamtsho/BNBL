package com.pms.system.goalsheet;

import java.math.BigDecimal;
import java.util.List;

import com.pms.system.pms.entity.Goal;

public final class GoalSheetWeightageValidator {

	private static final BigDecimal REQUIRED_TOTAL = BigDecimal.valueOf(100);

	private GoalSheetWeightageValidator() {
	}

	public static List<Goal> activeGoals(List<Goal> goals) {
		return goals.stream()
				.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
				.toList();
	}

	public static BigDecimal requireOneHundredPercent(List<Goal> goals) {
		List<Goal> activeGoals = activeGoals(goals);
		if (activeGoals.isEmpty()) {
			throw new IllegalStateException("Add at least one active goal before assignment or acceptance.");
		}

		BigDecimal total = BigDecimal.ZERO;
		for (Goal goal : activeGoals) {
			Double weightage = goal.getWeightage();
			if (weightage == null || !Double.isFinite(weightage)
					|| weightage < 0 || weightage > 100) {
				throw new IllegalStateException("Every active goal must have a weightage between 0% and 100%.");
			}
			total = total.add(BigDecimal.valueOf(weightage));
		}
		if (total.compareTo(REQUIRED_TOTAL) != 0) {
			throw new IllegalStateException(
					"Active goal weightages must total exactly 100%. Current total: "
							+ total.stripTrailingZeros().toPlainString() + "%.");
		}
		return total;
	}
}
