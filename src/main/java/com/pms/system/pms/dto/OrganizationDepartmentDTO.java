package com.pms.system.pms.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class OrganizationDepartmentDTO {

	private final String name;
	private final int employeeCount;
	private final OrgChartDTO head;
	private final List<OrgChartDTO> employees;
}
