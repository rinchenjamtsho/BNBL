package com.pms.system.goalsheet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;

import org.junit.jupiter.api.Test;

import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformanceCycleAppraisalPeriod;

class GoalRatingWindowPolicyTest {

	@Test
	void opensAnnualRatingsWithinItsSingleInclusivePeriodRegardlessOfStatus() {
		PerformanceCycle cycle = cycle(AppraisalCycleType.ANNUAL, PerformanceCycleStatus.DRAFT);
		cycle.setAppraisalPeriods(periods(
				"2026-04-01", "2026-04-10"));

		assertTrue(GoalRatingWindowPolicy.isOpen(cycle, LocalDate.parse("2026-04-01")));
		assertTrue(GoalRatingWindowPolicy.isOpen(cycle, LocalDate.parse("2026-04-10")));
		assertFalse(GoalRatingWindowPolicy.isOpen(cycle, LocalDate.parse("2026-04-11")));
	}

	@Test
	void opensMidYearAndQuarterlyRatingsWithinAnyConfiguredPeriod() {
		PerformanceCycle midYear = cycle(AppraisalCycleType.MID_YEAR, PerformanceCycleStatus.COMPLETED);
		midYear.setAppraisalPeriods(periods("2026-02-01", "2026-02-10", "2026-08-01", "2026-08-10"));
		assertTrue(GoalRatingWindowPolicy.isOpen(midYear, LocalDate.parse("2026-08-05")));
		assertFalse(GoalRatingWindowPolicy.isOpen(midYear, LocalDate.parse("2026-07-31")));

		PerformanceCycle quarterly = cycle(AppraisalCycleType.QUARTERLY, PerformanceCycleStatus.DRAFT);
		quarterly.setAppraisalPeriods(periods(
				"2026-01-01", "2026-01-10",
				"2026-04-01", "2026-04-10",
				"2026-07-01", "2026-07-10",
				"2026-10-01", "2026-10-10"));
		assertTrue(GoalRatingWindowPolicy.isOpen(quarterly, LocalDate.parse("2026-10-05")));
	}

	@Test
	void requiresEveryPeriodAndDoesNotEnableMonthlyCheckIns() {
		PerformanceCycle incompleteQuarterly = cycle(AppraisalCycleType.QUARTERLY, PerformanceCycleStatus.APPRAISAL_OPEN);
		incompleteQuarterly.setAppraisalPeriods(periods("2026-04-01", "2026-04-10"));
		assertFalse(GoalRatingWindowPolicy.isOpen(incompleteQuarterly, LocalDate.parse("2026-04-05")));

		PerformanceCycle monthly = cycle(AppraisalCycleType.MONTHLY, PerformanceCycleStatus.APPRAISAL_OPEN);
		assertFalse(GoalRatingWindowPolicy.isOpen(monthly, LocalDate.parse("2026-04-05")));
	}

	@Test
	void doesNotOpenRatingsForInactiveCyclesOrInvalidPeriods() {
		PerformanceCycle cycle = cycle(AppraisalCycleType.ANNUAL, PerformanceCycleStatus.APPRAISAL_OPEN);
		cycle.setAppraisalPeriods(periods("2026-04-01", "2026-04-10"));
		cycle.setActive(false);

		assertFalse(GoalRatingWindowPolicy.isOpen(cycle, LocalDate.parse("2026-04-05")));
	}

	private ArrayList<PerformanceCycleAppraisalPeriod> periods(String... dates) {
		ArrayList<PerformanceCycleAppraisalPeriod> periods = new ArrayList<>();
		for (int index = 0; index < dates.length; index += 2) {
			PerformanceCycleAppraisalPeriod period = new PerformanceCycleAppraisalPeriod();
			period.setStartDate(LocalDate.parse(dates[index]));
			period.setEndDate(LocalDate.parse(dates[index + 1]));
			periods.add(period);
		}
		return periods;
	}

	private PerformanceCycle cycle(AppraisalCycleType type, PerformanceCycleStatus status) {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setCycleType(type);
		cycle.setStatus(status);
		cycle.setActive(true);
		return cycle;
	}
}
