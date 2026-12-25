package com.pms.system.goalsheet;

import java.time.Year;

public final class GoalSheetFinancialYear {

	private GoalSheetFinancialYear() {
	}

	public static int nextFinancialYear() {
		return Year.now().plusYears(1).getValue();
	}
}
