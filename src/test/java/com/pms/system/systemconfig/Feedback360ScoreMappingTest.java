package com.pms.system.systemconfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class Feedback360ScoreMappingTest {

	@Test
	void retainsWorkbookDefaultMapping() {
		Feedback360ScoreMapping mapping = Feedback360ScoreMapping.defaults();

		assertEquals(new BigDecimal("12"), mapping.scoreForRating(BigDecimal.ONE));
		assertEquals(new BigDecimal("7"), mapping.scoreForRating(BigDecimal.valueOf(2)));
		assertEquals(new BigDecimal("4"), mapping.scoreForRating(BigDecimal.valueOf(3)));
		assertEquals(new BigDecimal("2"), mapping.scoreForRating(BigDecimal.valueOf(4)));
		assertEquals(BigDecimal.ZERO, mapping.scoreForRating(BigDecimal.valueOf(5)));
	}

	@Test
	void rejectsScoreMappingsThatAreNotStrictlyDescending() {
		assertThrows(IllegalStateException.class, () ->
				new Feedback360ScoreMapping(
						BigDecimal.valueOf(12), BigDecimal.valueOf(7), BigDecimal.valueOf(8),
						BigDecimal.valueOf(2), BigDecimal.ZERO));
	}
}
