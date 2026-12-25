package com.pms.system.organization.entity;

public enum OrganizationRole {
	CEO("CEO", null),
	DIRECTOR("Director", CEO),
	DIVISION_CHIEF("Division Chief", DIRECTOR),
	MANAGER("Manager", DIVISION_CHIEF),
	EMPLOYEE("Employee", MANAGER);

	private final String label;
	private final OrganizationRole parentRole;

	OrganizationRole(String label, OrganizationRole parentRole) {
		this.label = label;
		this.parentRole = parentRole;
	}

	public String getLabel() {
		return label;
	}

	public OrganizationRole getParentRole() {
		return parentRole;
	}
}
