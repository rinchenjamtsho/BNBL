package com.pms.system.pms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tbl_goal_sheet_permission")
@Getter
@Setter
@NoArgsConstructor
public class GoalSheetPermission {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "role_id", nullable = false, unique = true)
	private Long roleId;

	@Column(name = "can_create_goal_sheet", nullable = false)
	private boolean canCreateGoalSheet;
}
