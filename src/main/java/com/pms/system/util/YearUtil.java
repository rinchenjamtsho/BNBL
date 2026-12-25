package com.pms.system.util;

import java.time.Year;
import java.util.List;
import java.util.stream.IntStream;


//this util is use to load year in the dropdwon
public class YearUtil {
	public static List<Integer> getExamYears() {

		int currentYear = Year.now(com.pms.system.util.DateUtil.APPLICATION_ZONE).getValue();

		return IntStream.rangeClosed(currentYear - 1, currentYear + 1).boxed().toList();
	}
}
