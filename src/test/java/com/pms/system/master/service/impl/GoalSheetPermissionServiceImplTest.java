package com.pms.system.master.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.pms.system.pms.entity.GoalSheetPermission;
import com.pms.system.pms.repository.GoalSheetPermissionRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.RoleRepository;

class GoalSheetPermissionServiceImplTest {

	@Test
	void chiefHrCanManagePermissionsAndCreateGoalSheetsWithoutConfiguration() {
		GoalSheetPermissionRepository permissionRepository = mock(GoalSheetPermissionRepository.class);
		GoalSheetPermissionServiceImpl service =
				new GoalSheetPermissionServiceImpl(permissionRepository, mock(RoleRepository.class));
		Role role = new Role();
		role.setRoleId(7L);
		role.setRoleName("ROLE_CHIEF_HR");
		User user = new User();
		user.addRole(role);
		when(permissionRepository.findByRoleId(7L)).thenReturn(Optional.empty());

		assertTrue(service.canManagePermissions(user));
		assertTrue(service.canCreateGoalSheet(user));
	}

	@Test
	void osmCanCreateGoalSheetsWithoutConfiguration() {
		GoalSheetPermissionRepository permissionRepository = mock(GoalSheetPermissionRepository.class);
		GoalSheetPermissionServiceImpl service =
				new GoalSheetPermissionServiceImpl(permissionRepository, mock(RoleRepository.class));
		Role role = new Role();
		role.setRoleName("OSM");
		User user = new User();
		user.addRole(role);

		assertTrue(service.canCreateGoalSheet(user));
	}

	@Test
	void configuredRoleCanCreateGoalSheets() {
		GoalSheetPermissionRepository permissionRepository = mock(GoalSheetPermissionRepository.class);
		GoalSheetPermissionServiceImpl service =
				new GoalSheetPermissionServiceImpl(permissionRepository, mock(RoleRepository.class));
		Role role = new Role();
		role.setRoleId(7L);
		role.setRoleName("DIRECTOR");
		User user = new User();
		user.addRole(role);
		GoalSheetPermission permission = new GoalSheetPermission();
		permission.setCanCreateGoalSheet(true);
		when(permissionRepository.findByRoleId(7L)).thenReturn(Optional.of(permission));

		assertFalse(service.canManagePermissions(user));
		assertTrue(service.canCreateGoalSheet(user));
	}
}
