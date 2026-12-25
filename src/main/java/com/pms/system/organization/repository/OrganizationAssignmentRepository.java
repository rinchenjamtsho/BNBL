package com.pms.system.organization.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pms.system.organization.entity.OrganizationAssignment;
import com.pms.system.organization.entity.OrganizationRole;

public interface OrganizationAssignmentRepository extends JpaRepository<OrganizationAssignment, Long> {

	Optional<OrganizationAssignment> findByEmployeeId(Long employeeId);

	List<OrganizationAssignment> findAllByOrderByEmployeeIdAsc();

	List<OrganizationAssignment> findByReportsToEmployeeId(Long reportsToEmployeeId);

	List<OrganizationAssignment> findByRole(OrganizationRole role);
}
