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
		if (isBoardRouted(subject)) {
			return hasRole(roles, "BOARD", "COMPANY_SECRETARY", "CS");
		}
		if (subject != null && isDirector(subject)) {
			return hasRole(roles, "CEO") || hasTitle(actor, "ceo", "chief executive");
		}
		boolean directSupervisor = actor != null && actor.getId() != null
				&& (actor.getId().equals(supervisorId)
						|| subject != null && subject.getManager() != null
								&& actor.getId().equals(subject.getManager().getId()));
		if (subject != null && isChief(subject) && isDirectorApprover(actor, roles, subject)) {
			return directSupervisor || sameVertical(actor, subject);
		}
		return directSupervisor;
	}

	private static boolean isBoardRouted(Employee subject) {
		return subject != null && (hasTitle(subject, "ceo", "chief executive", "company secretary")
				|| isIadChief(subject));
	}

	private static boolean isIadChief(Employee employee) {
		if (!hasTitle(employee, "chief")) {
			return false;
		}
		String title = text(employee.getPositionJobTitle()) + " " + text(employee.getDesignationCode());
		String department = text(employee.getDepartment()) + " " + text(employee.getDepartmentCode());
		return contains(title, "iad", "internal audit") || contains(department, "iad", "internal audit");
	}

	private static boolean isDirector(Employee employee) {
		return hasTitle(employee, "director");
	}

	private static boolean isChief(Employee employee) {
		return hasTitle(employee, "chief");
	}

	private static boolean isDirectorApprover(Employee actor, Set<String> roles, Employee subject) {
		return hasRole(roles, "DIRECTOR", "VERTICAL_DIRECTOR")
				|| hasTitle(actor, "director") && sameVertical(actor, subject);
	}

	private static boolean sameVertical(Employee first, Employee second) {
		return first != null && second != null
				&& first.getVerticalCode() != null && second.getVerticalCode() != null
				&& first.getVerticalCode().equalsIgnoreCase(second.getVerticalCode());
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
		return contains(title, terms);
	}

	private static boolean contains(String value, String... terms) {
		String normalized = value.toLowerCase(Locale.ROOT);
		return java.util.Arrays.stream(terms).anyMatch(normalized::contains);
	}

	private static String text(String value) {
		return value == null ? "" : value;
	}

	private static String normalize(String value) {
		return value == null ? "" : value.trim().toUpperCase(Locale.ROOT)
				.replace(' ', '_').replaceFirst("^ROLE_", "");
	}
}
