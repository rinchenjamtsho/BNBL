package com.pms.system.organization.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ReportingHierarchy {

	private List<ReportingHierarchyNode> members;
	private String message;
	private boolean circularReference;
}
