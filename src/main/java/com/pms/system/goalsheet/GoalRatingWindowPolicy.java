package com.pms.system.goalsheet;

import java.time.LocalDate;
import java.util.List;

import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformanceCycleAppraisalPeriod;

public final class GoalRatingWindowPolicy {

	private GoalRatingWindowPolicy() {
	}

	public static boolean isOpen(PerformanceCycle cycle) {
		return isOpen(cycle, LocalDate.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
	}

	public static boolean isOpen(PerformanceCycle cycle, LocalDate currentDate) {
		if (cycle == null || currentDate == null || !Boolean.TRUE.equals(cycle.getActive())
				|| cycle.getCycleType() == null) {
			return false;
		}

		List<PerformanceCycleAppraisalPeriod> periods = cycle.getAppraisalPeriods();
		if ((periods == null || periods.isEmpty())
				&& cycle.getAppraisalStartDate() != null && cycle.getAppraisalEndDate() != null) {
			PerformanceCycleAppraisalPeriod legacyPeriod = new PerformanceCycleAppraisalPeriod();
			legacyPeriod.setStartDate(cycle.getAppraisalStartDate());
			legacyPeriod.setEndDate(cycle.getAppraisalEndDate());
			periods = List.of(legacyPeriod);
		}

		int expectedPeriods = expectedPeriodCount(cycle.getCycleType());
		if (periods == null || periods.size() != expectedPeriods) {
			return false;
		}
		List<PerformanceCycleAppraisalPeriod> configuredPeriods = periods;
		if (configuredPeriods.stream().anyMatch(period -> period == null
						|| period.getStartDate() == null || period.getEndDate() == null
						|| period.getStartDate().isAfter(period.getEndDate()))) {
			return false;
		}

		return configuredPeriods.stream().anyMatch(period ->
				!currentDate.isBefore(period.getStartDate()) && !currentDate.isAfter(period.getEndDate()));
	}

	public static int expectedPeriodCount(AppraisalCycleType cycleType) {
		if (cycleType == null) {
			return 0;
		}
		return switch (cycleType) {
			case QUARTERLY, MID_YEAR -> 1;
			case ANNUAL -> 1;
			case MONTHLY -> 0;
		};
	}
}
