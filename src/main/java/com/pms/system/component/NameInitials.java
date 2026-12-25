package com.pms.system.component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

/**
 * Template helper: {@code ${@nameInitials.of(employee.employeeName)}} → "DN" for "Dorji Namgyal Rinchhen".
 */
@Component("nameInitials")
public class NameInitials {

	public String of(String name) {
		if (name == null || name.isBlank()) {
			return "?";
		}
		List<String> parts = Arrays.stream(name.trim().split("\\s+")).toList();
		String first = parts.get(0).substring(0, 1);
		String second = parts.size() > 1 ? parts.get(1).substring(0, 1) : "";
		return (first + second).toUpperCase(Locale.ROOT);
	}
}
