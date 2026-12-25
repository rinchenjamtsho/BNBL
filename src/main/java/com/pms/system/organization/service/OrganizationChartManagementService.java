package com.pms.system.organization.service;

import java.util.List;

import com.pms.system.organization.entity.OrganizationAssignment;
import com.pms.system.organization.entity.OrganizationRole;
import com.pms.system.pms.dto.OrgChartDTO;
import com.pms.system.pms.entity.Employee;

public interface OrganizationChartManagementService {

	List<Employee> getEmployees();

	List<OrganizationAssignment> getAssignments();

	List<OrgChartDTO> getDesignedOrganizationTree();

	void saveAssignment(Long employeeId, OrganizationRole role, Long reportsToEmployeeId);

	void deleteAssignment(Long employeeId);
}
