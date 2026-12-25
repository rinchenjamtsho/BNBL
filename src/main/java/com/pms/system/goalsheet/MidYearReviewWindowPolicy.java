package com.pms.system.goalsheet;

import java.time.LocalDate;

import com.pms.system.pms.entity.PerformanceCycle;

public final class MidYearReviewWindowPolicy {

	private MidYearReviewWindowPolicy() {
	}

	public static boolean isOpen(PerformanceCycle cycle) {
		return isOpen(cycle, LocalDate.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
	}

	public static boolean isOpen(PerformanceCycle cycle, LocalDate currentDate) {
		if (cycle == null || currentDate == null || !Boolean.TRUE.equals(cycle.getActive())
				|| cycle.getMidYearStartDate() == null || cycle.getMidYearEndDate() == null
				|| cycle.getMidYearStartDate().isAfter(cycle.getMidYearEndDate())) {
			return false;
		}
		return !currentDate.isBefore(cycle.getMidYearStartDate())
				&& !currentDate.isAfter(cycle.getMidYearEndDate());
	}
}
