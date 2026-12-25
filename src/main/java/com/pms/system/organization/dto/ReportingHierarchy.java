package com.pms.system.organization.dto;

import java.util.List;

import lombok.Getter;

@Getter
public class ReportingHierarchy {

	/** Reporting chain from the top authority down to the selected employee (last). */
	private final List<ReportingHierarchyNode> members;
	/** Technical explanation of why the chain stopped early, or null. */
	private final String message;
	private final boolean circularReference;
	/** Short, user-facing version of {@link #message}. */
	private final String displayMessage;
	private final List<ReportingHierarchyNode> directReports;

	public ReportingHierarchy(List<ReportingHierarchyNode> members, String message, boolean circularReference) {
		this(members, message, circularReference, message, List.of());
	}

	public ReportingHierarchy(List<ReportingHierarchyNode> members, String message, boolean circularReference,
			String displayMessage, List<ReportingHierarchyNode> directReports) {
		this.members = members;
		this.message = message;
		this.circularReference = circularReference;
		this.displayMessage = displayMessage;
		this.directReports = directReports == null ? List.of() : directReports;
	}

	public List<ReportingHierarchyNode> getManagers() {
		return members.stream().filter(member -> !member.isCurrentEmployee()).toList();
	}

	public ReportingHierarchyNode getCurrent() {
		return members.stream().filter(ReportingHierarchyNode::isCurrentEmployee).findFirst().orElse(null);
	}
}
