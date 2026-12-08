package com.pms.system.goal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class GoalAchievementCalculatorTest {

	@Test
	void calculatesCorporateAchievementWithExistingPercentageRules() {
		assertEquals(new BigDecimal("50.00"),
				GoalAchievementCalculator.calculatePercentage("200", "100"));
		assertEquals(new BigDecimal("75.00"),
				GoalAchievementCalculator.calculatePercentage("200%", "150"));
		assertNull(GoalAchievementCalculator.calculatePercentage("0", "10"));
		assertNull(GoalAchievementCalculator.calculatePercentage("not numeric", "10"));
	}
}
