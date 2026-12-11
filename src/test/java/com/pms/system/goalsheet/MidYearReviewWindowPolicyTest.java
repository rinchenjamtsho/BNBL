package com.pms.system.goalsheet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.pms.system.pms.entity.PerformanceCycle;

class MidYearReviewWindowPolicyTest {

	@Test
	void opensOnInclusiveConfiguredDatesRegardlessOfCycleStatus() {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setActive(true);
		cycle.setMidYearStartDate(LocalDate.parse("2026-06-01"));
		cycle.setMidYearEndDate(LocalDate.parse("2026-06-30"));

		assertTrue(MidYearReviewWindowPolicy.isOpen(cycle, LocalDate.parse("2026-06-01")));
		assertTrue(MidYearReviewWindowPolicy.isOpen(cycle, LocalDate.parse("2026-06-30")));
		assertFalse(MidYearReviewWindowPolicy.isOpen(cycle, LocalDate.parse("2026-05-31")));
		assertFalse(MidYearReviewWindowPolicy.isOpen(cycle, LocalDate.parse("2026-07-01")));
	}

	@Test
	void doesNotOpenForInactiveOrUnconfiguredCycles() {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setActive(false);
		cycle.setMidYearStartDate(LocalDate.parse("2026-06-01"));
		cycle.setMidYearEndDate(LocalDate.parse("2026-06-30"));

		assertFalse(MidYearReviewWindowPolicy.isOpen(cycle, LocalDate.parse("2026-06-15")));

		cycle.setActive(true);
		cycle.setMidYearEndDate(null);
		assertFalse(MidYearReviewWindowPolicy.isOpen(cycle, LocalDate.parse("2026-06-15")));
	}
}
