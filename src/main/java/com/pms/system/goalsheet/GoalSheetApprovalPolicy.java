package com.pms.system.goalsheet;

import java.util.Locale;
import java.util.Set;

import com.pms.system.pms.entity.Employee;

public final class GoalSheetApprovalPolicy {

	private GoalSheetApprovalPolicy() {
	}

	public static boolean canApprove(String templateCode, Long supervisorId, Employee subject,
			Employee actor, Set<String> roles) {
		if (hasRole(roles, "ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR", "APPROVER")) {
			return true;
		}
		if ("CorporateScorecard_Assessment".equals(templateCode)) {
			return hasRole(roles, "BOARD");
		}
		if (isChiefExecutive(subject)) {
			return hasRole(roles, "BOARD")
					&& (supervisorId == null
							|| actor != null && actor.getId() != null && actor.getId().equals(supervisorId));
		}
		return actor != null && actor.getId() != null && actor.getId().equals(supervisorId);
	}

	public static boolean isChiefExecutive(Employee employee) {
		return hasTitle(employee, "ceo", "chief executive");
	}

	private static boolean hasRole(Set<String> roles, String... expected) {
		if (roles == null) {
			return false;
		}
		return roles.stream().map(GoalSheetApprovalPolicy::normalize)
				.anyMatch(role -> java.util.Arrays.stream(expected)
						.map(GoalSheetApprovalPolicy::normalize)
						.anyMatch(role::equals));
	}

	private static boolean hasTitle(Employee employee, String... terms) {
		if (employee == null) {
			return false;
		}
		String title = (text(employee.getPositionJobTitle()) + " " + text(employee.getDesignationCode()))
				.toLowerCase(Locale.ROOT);
		return java.util.Arrays.stream(terms).anyMatch(title::contains);
	}

	private static String text(String value) {
		return value == null ? "" : value;
	}

	private static String normalize(String value) {
		return value == null ? "" : value.trim().toUpperCase(Locale.ROOT)
				.replace(' ', '_').replaceFirst("^ROLE_", "");
	}
}
