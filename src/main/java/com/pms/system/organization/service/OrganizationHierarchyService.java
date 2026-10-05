package com.pms.system.organization.service;

import com.pms.system.pms.dto.OrgChartDTO;

public interface OrganizationHierarchyService {

	/**
	 * Get organization hierarchy starting from a particular employee.
	 */
	OrgChartDTO getOrganizationTree(Long employeeId);

	/**
	 * Get the complete organization hierarchy, normally starting from CEO/top-level
	 * employee.
	 */
	OrgChartDTO getFullOrganizationTree();
}
