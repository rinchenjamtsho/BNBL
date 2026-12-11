package com.pms.system.menu.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.pms.system.menu.entity.Menu;
import com.pms.system.menu.entity.RoleMenuPermission;
import com.pms.system.menu.mapper.RoleMenuPermissionMapper;
import com.pms.system.menu.repository.MenuRepository;
import com.pms.system.menu.repository.RoleMenuPermissionRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.RoleMenuMapRepository;
import com.pms.system.user.repository.RoleRepository;
import com.pms.system.user.repository.UserRepository;

class RoleMenuPermissionServiceImplTest {

	@Test
	void checksPermissionsForTheUsersAssignedRoleAndMenuUrl() {
		RoleMenuPermissionRepository permissions = mock(RoleMenuPermissionRepository.class);
		UserRepository users = mock(UserRepository.class);
		MenuRepository menus = mock(MenuRepository.class);
		Role role = new Role();
		role.setRoleId(7L);
		User user = new User();
		user.addRole(role);
		when(users.findByUsername("config-user")).thenReturn(Optional.of(user));

		Menu menu = new Menu();
		menu.setId(5L);
		menu.setMenuUrl("/executive-goal-sheet-setters");
		menu.setActive(true);
		when(menus.findAllByMenuUrl("/executive-goal-sheet-setters"))
				.thenReturn(List.of(menu));
		RoleMenuPermission permission = new RoleMenuPermission();
		permission.setMenu(menu);
		permission.setCanView(true);
		permission.setCanCreate(true);
		permission.setCanDelete(false);
		when(permissions.findByRole_RoleId(7L)).thenReturn(List.of(permission));

		RoleMenuPermissionServiceImpl service = new RoleMenuPermissionServiceImpl(
				permissions, mock(RoleRepository.class), menus,
				mock(RoleMenuPermissionMapper.class), mock(RoleMenuMapRepository.class), users);

		assertTrue(service.hasPermission("config-user", "/executive-goal-sheet-setters/", "VIEW"));
		assertTrue(service.hasPermission("config-user", "/executive-goal-sheet-setters", "CREATE"));
		assertFalse(service.hasPermission("config-user", "/executive-goal-sheet-setters", "DELETE"));
		assertFalse(service.hasPermission("config-user", "/goal-sheet-permissions", "VIEW"));
	}

	@Test
	void deniesUnknownUsersAndPermissionCodes() {
		UserRepository users = mock(UserRepository.class);
		MenuRepository menus = mock(MenuRepository.class);
		when(users.findByUsername("missing-user")).thenReturn(Optional.empty());
		Menu menu = new Menu();
		menu.setMenuUrl("/executive-goal-sheet-setters");
		menu.setActive(true);
		when(menus.findAllByMenuUrl("/executive-goal-sheet-setters")).thenReturn(List.of(menu));
		RoleMenuPermissionServiceImpl service = new RoleMenuPermissionServiceImpl(
				mock(RoleMenuPermissionRepository.class), mock(RoleRepository.class),
				menus, mock(RoleMenuPermissionMapper.class), mock(RoleMenuMapRepository.class), users);

		assertFalse(service.hasPermission("missing-user", "/executive-goal-sheet-setters", "VIEW"));
		assertFalse(service.hasPermission("missing-user", "/executive-goal-sheet-setters", "UNKNOWN"));
	}

	@Test
	void resolvesSiblingControllerRoutesToTheConfiguredListMenu() {
		RoleMenuPermissionRepository permissions = mock(RoleMenuPermissionRepository.class);
		UserRepository users = mock(UserRepository.class);
		MenuRepository menus = mock(MenuRepository.class);
		Role role = new Role();
		role.setRoleId(9L);
		User user = new User();
		user.addRole(role);
		when(users.findByUsername("feedback-manager")).thenReturn(Optional.of(user));

		Menu feedbackRequestsMenu = new Menu();
		feedbackRequestsMenu.setId(12L);
		feedbackRequestsMenu.setMenuUrl("/feedback-requests/all");
		feedbackRequestsMenu.setActive(true);
		when(menus.findAllByMenuUrl("/feedback-requests/annual-360")).thenReturn(List.of());
		when(menus.findAllByMenuUrl("/feedback-requests")).thenReturn(List.of());
		when(menus.findAll()).thenReturn(List.of(feedbackRequestsMenu));
		RoleMenuPermission permission = new RoleMenuPermission();
		permission.setMenu(feedbackRequestsMenu);
		permission.setCanView(true);
		when(permissions.findByRole_RoleId(9L)).thenReturn(List.of(permission));

		RoleMenuPermissionServiceImpl service = new RoleMenuPermissionServiceImpl(
				permissions, mock(RoleRepository.class), menus,
				mock(RoleMenuPermissionMapper.class), mock(RoleMenuMapRepository.class), users);

		assertTrue(service.hasMenu("/feedback-requests/annual-360"));
		assertTrue(service.hasPermission("feedback-manager", "/feedback-requests/annual-360", "VIEW"));
		assertFalse(service.hasPermission("feedback-manager", "/feedback-requests/annual-360", "EDIT"));
	}

	@Test
	void resolvesEmployeeProfileIdsToTheAssignedProfileMenuTemplate() {
		UserRepository users = mock(UserRepository.class);
		MenuRepository menus = mock(MenuRepository.class);
		RoleMenuMapRepository roleMenus = mock(RoleMenuMapRepository.class);
		RoleMenuPermissionRepository permissions = mock(RoleMenuPermissionRepository.class);
		Role role = new Role();
		role.setRoleId(10L);
		User user = new User();
		user.addRole(role);
		when(users.findByUsername("profile-viewer")).thenReturn(Optional.of(user));

		Menu profileMenu = new Menu();
		profileMenu.setId(31L);
		profileMenu.setMenuUrl("/employees/{id}/profile");
		Menu employeeListMenu = new Menu();
		employeeListMenu.setId(32L);
		employeeListMenu.setMenuUrl("/employees/all");
		when(menus.findAllByMenuUrl("/employees/42/profile")).thenReturn(List.of());
		when(menus.findAll()).thenReturn(List.of(profileMenu, employeeListMenu));
		when(roleMenus.findMenusByRoleId(10L)).thenReturn(List.of(profileMenu));
		when(permissions.findByRole_RoleId(10L)).thenReturn(List.of());

		RoleMenuPermissionServiceImpl service = new RoleMenuPermissionServiceImpl(
				permissions, mock(RoleRepository.class), menus,
				mock(RoleMenuPermissionMapper.class), roleMenus, users);

		assertTrue(service.hasMenu("/employees/42/profile"));
		assertTrue(service.hasPermission("profile-viewer", "/employees/42/profile", "VIEW"));
		assertTrue(service.hasPermission("profile-viewer", "/employees/42/profile", "EDIT"));
		assertTrue(service.hasPermission("profile-viewer", "/employees/42/profile", "DELETE"));
	}

	@Test
	void aggregatesPermissionsAcrossDuplicateMenuUrls() {
		RoleMenuPermissionRepository permissions = mock(RoleMenuPermissionRepository.class);
		UserRepository users = mock(UserRepository.class);
		MenuRepository menus = mock(MenuRepository.class);
		Role role = new Role();
		role.setRoleId(11L);
		User user = new User();
		user.addRole(role);
		when(users.findByUsername("menu-user")).thenReturn(Optional.of(user));

		Menu firstMenu = new Menu();
		firstMenu.setId(21L);
		firstMenu.setMenuUrl("/shared-page");
		firstMenu.setActive(true);
		Menu secondMenu = new Menu();
		secondMenu.setId(22L);
		secondMenu.setMenuUrl("/shared-page");
		secondMenu.setActive(true);
		when(menus.findAllByMenuUrl("/shared-page")).thenReturn(List.of(firstMenu, secondMenu));

		RoleMenuPermission permission = new RoleMenuPermission();
		permission.setMenu(secondMenu);
		permission.setCanView(true);
		when(permissions.findByRole_RoleId(11L)).thenReturn(List.of(permission));

		RoleMenuPermissionServiceImpl service = new RoleMenuPermissionServiceImpl(
				permissions, mock(RoleRepository.class), menus,
				mock(RoleMenuPermissionMapper.class), mock(RoleMenuMapRepository.class), users);

		assertTrue(service.hasMenu("/shared-page"));
		assertTrue(service.hasPermission("menu-user", "/shared-page", "VIEW"));
	}

	@Test
	void roleMenuAssignmentGrantsAllActionsWithoutPermissionRows() {
		UserRepository users = mock(UserRepository.class);
		MenuRepository menus = mock(MenuRepository.class);
		RoleMenuPermissionRepository permissions = mock(RoleMenuPermissionRepository.class);
		RoleMenuMapRepository roleMenus = mock(RoleMenuMapRepository.class);
		Role role = new Role();
		role.setRoleId(15L);
		User user = new User();
		user.addRole(role);
		when(users.findByUsername("menu-user")).thenReturn(Optional.of(user));

		Menu assignedMenu = new Menu();
		assignedMenu.setId(25L);
		assignedMenu.setMenuUrl("/menus/rolemenumap-form");
		assignedMenu.setActive(false);
		when(menus.findAllByMenuUrl("/menus/rolemenumap-form")).thenReturn(List.of(assignedMenu));
		when(roleMenus.findMenusByRoleId(15L)).thenReturn(List.of(assignedMenu));
		when(permissions.findByRole_RoleId(15L)).thenReturn(List.of());

		RoleMenuPermissionServiceImpl service = new RoleMenuPermissionServiceImpl(
				permissions, mock(RoleRepository.class), menus,
				mock(RoleMenuPermissionMapper.class), roleMenus, users);

		assertTrue(service.hasPermission("menu-user", "/menus/rolemenumap-form", "VIEW"));
		assertTrue(service.hasPermission("menu-user", "/menus/rolemenumap-form", "CREATE"));
		assertTrue(service.hasPermission("menu-user", "/menus/rolemenumap-form", "EDIT"));
		assertTrue(service.hasPermission("menu-user", "/menus/rolemenumap-form", "DELETE"));
		assertTrue(service.hasPermission("menu-user", "/menus/rolemenumap-form", "SUBMIT"));
		assertTrue(service.hasPermission("menu-user", "/menus/rolemenumap-form", "APPROVE"));
		assertFalse(service.hasPermission("menu-user", "/menus/rolemenumap-form", "UNKNOWN"));
	}

	@Test
	void resolvesExecutiveWeightConfigurationPageToTheAssignedSystemConfigMenu() {
		UserRepository users = mock(UserRepository.class);
		MenuRepository menus = mock(MenuRepository.class);
		RoleMenuMapRepository roleMenus = mock(RoleMenuMapRepository.class);
		RoleMenuPermissionRepository permissions = mock(RoleMenuPermissionRepository.class);
		Role role = new Role();
		role.setRoleId(16L);
		User user = new User();
		user.addRole(role);
		when(users.findByUsername("config-user")).thenReturn(Optional.of(user));

		Menu configMenu = new Menu();
		configMenu.setId(26L);
		configMenu.setMenuUrl("/system-config/all");
		Menu weightsMenu = new Menu();
		weightsMenu.setId(27L);
		weightsMenu.setMenuUrl("/system-config/executive-weights");
		when(menus.findAllByMenuUrl("/system-config/executive-weights")).thenReturn(List.of(weightsMenu));
		when(menus.findAllByMenuUrl("/system-config/all")).thenReturn(List.of(configMenu));
		when(menus.findAllByMenuUrl("/system-config")).thenReturn(List.of());
		when(menus.findAll()).thenReturn(List.of(configMenu, weightsMenu));
		when(roleMenus.findMenusByRoleId(16L)).thenReturn(List.of(configMenu));

		RoleMenuPermission editPermission = new RoleMenuPermission();
		editPermission.setMenu(configMenu);
		editPermission.setCanEdit(true);
		when(permissions.findByRole_RoleId(16L)).thenReturn(List.of(editPermission));

		RoleMenuPermissionServiceImpl service = new RoleMenuPermissionServiceImpl(
				permissions, mock(RoleRepository.class), menus,
				mock(RoleMenuPermissionMapper.class), roleMenus, users);

		assertTrue(service.hasMenu("/system-config/executive-weights"));
		assertTrue(service.hasPermission("config-user", "/system-config/executive-weights", "VIEW"));
		assertTrue(service.hasPermission("config-user", "/system-config/executive-weights", "EDIT"));
	}

	@Test
	void resolvesMenuCreationPostToTheAssignedMenuFormCreatePermission() {
		UserRepository users = mock(UserRepository.class);
		MenuRepository menus = mock(MenuRepository.class);
		RoleMenuMapRepository roleMenus = mock(RoleMenuMapRepository.class);
		RoleMenuPermissionRepository permissions = mock(RoleMenuPermissionRepository.class);
		Role role = new Role();
		role.setRoleId(17L);
		User user = new User();
		user.addRole(role);
		when(users.findByUsername("menu-admin")).thenReturn(Optional.of(user));

		Menu menuForm = new Menu();
		menuForm.setId(28L);
		menuForm.setMenuUrl("/menus/menu-form");
		when(menus.findAllByMenuUrl("/menus/menu-form")).thenReturn(List.of(menuForm));
		when(roleMenus.findMenusByRoleId(17L)).thenReturn(List.of(menuForm));
		when(permissions.findByRole_RoleId(17L)).thenReturn(List.of());

		RoleMenuPermissionServiceImpl service = new RoleMenuPermissionServiceImpl(
				permissions, mock(RoleRepository.class), menus,
				mock(RoleMenuPermissionMapper.class), roleMenus, users);

		assertTrue(service.hasMenu("/menus/add"));
		assertTrue(service.hasPermission("menu-admin", "/menus/add", "CREATE"));
		assertTrue(service.hasPermission("menu-admin", "/menus/add", "EDIT"));
	}

	@Test
	void authorizesRoleMenuApiUsingTheRoleMenuMappingPageAssignment() {
		UserRepository users = mock(UserRepository.class);
		MenuRepository menus = mock(MenuRepository.class);
		RoleMenuMapRepository roleMenus = mock(RoleMenuMapRepository.class);
		RoleMenuPermissionRepository permissions = mock(RoleMenuPermissionRepository.class);
		Role role = new Role();
		role.setRoleId(18L);
		User user = new User();
		user.addRole(role);
		when(users.findByUsername("menu-admin")).thenReturn(Optional.of(user));

		Menu roleMenuMappingPage = new Menu();
		roleMenuMappingPage.setId(29L);
		roleMenuMappingPage.setMenuUrl("/menus/rolemenumap-form");
		when(menus.findAllByMenuUrl("/menus/rolemenumap-form")).thenReturn(List.of(roleMenuMappingPage));
		when(roleMenus.findMenusByRoleId(18L)).thenReturn(List.of(roleMenuMappingPage));
		when(permissions.findByRole_RoleId(18L)).thenReturn(List.of());

		RoleMenuPermissionServiceImpl service = new RoleMenuPermissionServiceImpl(
				permissions, mock(RoleRepository.class), menus,
				mock(RoleMenuPermissionMapper.class), roleMenus, users);

		assertTrue(service.hasMenu("/api/menu"));
		assertTrue(service.hasPermission("menu-admin", "/api/menu", "VIEW"));
		assertTrue(service.hasMenu("/api/savemenu"));
		assertTrue(service.hasPermission("menu-admin", "/api/savemenu", "CREATE"));
	}
}
