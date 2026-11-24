package com.pms.system.organization.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tbl_organization_assignment")
@Getter
@Setter
@NoArgsConstructor
public class OrganizationAssignment {

	@Id
	@Column(name = "employee_id")
	private Long employeeId;

	@Column(name = "reports_to_employee_id")
	private Long reportsToEmployeeId;

	@Enumerated(EnumType.STRING)
	@Column(name = "organization_role", nullable = false, length = 30)
	private OrganizationRole role;
}
