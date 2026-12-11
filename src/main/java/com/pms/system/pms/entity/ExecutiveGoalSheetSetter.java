package com.pms.system.pms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tbl_executive_goal_sheet_setter",
		uniqueConstraints = @UniqueConstraint(name = "uk_executive_goal_sheet_role", columnNames = "executive_role"))
@Getter
@Setter
@NoArgsConstructor
public class ExecutiveGoalSheetSetter {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "setter_role_id", nullable = false)
	private Long setterRoleId;

	@Column(name = "executive_role", nullable = false, length = 100)
	private String executiveRole;
}