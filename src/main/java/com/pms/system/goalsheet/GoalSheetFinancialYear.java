package com.pms.system.goalsheet;

import java.time.Year;

public final class GoalSheetFinancialYear {

	private GoalSheetFinancialYear() {
	}

	public static int nextFinancialYear() {
		return Year.now(com.pms.system.util.DateUtil.APPLICATION_ZONE).plusYears(1).getValue();
	}
}
