package com.pms.system.pms.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class OrgChartDTO {

	private Long employeeId;

	private String employeeCode;

	private String employeeName;

	private String designation;

	private String department;

	private String organizationalLevel;

	private String organizationalLevelKey;

	private String initials;

	private Long managerId;

	private Long directReportCount;

	@Builder.Default
	private List<OrgChartDTO> children = new ArrayList<>();
}