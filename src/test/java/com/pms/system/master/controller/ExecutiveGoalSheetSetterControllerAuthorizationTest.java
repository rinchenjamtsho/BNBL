package com.pms.system.master.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.master.service.ExecutiveGoalSheetSetterService;
import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.user.repository.RoleRepository;

class ExecutiveGoalSheetSetterControllerAuthorizationTest {

	@Test
	void roleWithMenuViewPermissionCanOpenConfiguration() {
		ExecutiveGoalSheetSetterService setterService = mock(ExecutiveGoalSheetSetterService.class);
		RoleMenuPermissionService menuPermissionService = mock(RoleMenuPermissionService.class);
		RoleRepository roleRepository = mock(RoleRepository.class);
		ExecutiveGoalSheetSetterController controller = new ExecutiveGoalSheetSetterController(
				setterService, menuPermissionService, roleRepository);
		when(menuPermissionService.hasPermission("configured-user", "/executive-goal-sheet-setters", "VIEW"))
				.thenReturn(true);
		when(roleRepository.findAll()).thenReturn(List.of());
		when(setterService.getAll()).thenReturn(List.of());

		ExtendedModelMap model = new ExtendedModelMap();
		assertEquals("master/executive-goal-sheet-setter-list",
				controller.list(model, () -> "configured-user"));
	}

	@Test
	void administratorWithoutMenuViewPermissionIsDenied() {
		RoleMenuPermissionService menuPermissionService = mock(RoleMenuPermissionService.class);
		ExecutiveGoalSheetSetterController controller = new ExecutiveGoalSheetSetterController(
				mock(ExecutiveGoalSheetSetterService.class), menuPermissionService, mock(RoleRepository.class));
		when(menuPermissionService.hasPermission("admin", "/executive-goal-sheet-setters", "VIEW"))
				.thenReturn(false);

		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.list(new ExtendedModelMap(), () -> "admin"));

		assertEquals(HttpStatus.FORBIDDEN, denied.getStatusCode());
	}
}
