package com.pms.system.organization.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ReportingHierarchyNode {

	private Long employeeId;
	private String employeeCode;
	private String employeeName;
	private String positionJobTitle;
	private String department;
	private String branch;
	private boolean currentEmployee;
}
