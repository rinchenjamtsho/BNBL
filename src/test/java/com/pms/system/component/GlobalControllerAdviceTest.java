package com.pms.system.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.menu.dto.MenuDTO;
import com.pms.system.menu.service.MenuService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.repository.NotificationRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.entity.UserRoles;
import com.pms.system.user.repository.UserRepository;

class GlobalControllerAdviceTest {

	@Test
	void resolvesEmployeeProfileMenuUrlForSignedInEmployee() {
		MenuService menuService = mock(MenuService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		NotificationRepository notificationRepository = mock(NotificationRepository.class);
		GlobalControllerAdvice advice = new GlobalControllerAdvice(
				menuService, userRepository, employeeRepository, notificationRepository);

		User user = new User();
		user.setId(5L);
		user.setEmailAddress("outdated-email@example.com");
		when(userRepository.findByUsername("employee01")).thenReturn(Optional.of(user));
		Employee employee = new Employee();
		employee.setId(42L);
		employee.setEmployeeCode("EMPLOYEE01");
		when(employeeRepository.findByEmployeeCodeIgnoreCase("employee01")).thenReturn(Optional.of(employee));
		when(employeeRepository.findByEmailIgnoreCase("employee@example.com")).thenReturn(Optional.of(employee));

		MenuDTO profileMenu = new MenuDTO(3L, "Employee Profile", "/employees/%7Bid%7D/profile");
		MenuDTO parent = new MenuDTO(1L, "My Account", null);
		parent.setChildren(List.of(profileMenu));
		when(menuService.getMenusByUserId(5L)).thenReturn(List.of(parent));

		ExtendedModelMap model = new ExtendedModelMap();
		List<MenuDTO> menus = advice.populateMenus(() -> "employee01", model);

		assertEquals("/employees/42/profile", menus.get(0).getChildren().get(0).getMenuUrl());
		assertEquals("/employees/42/profile", model.getAttribute("currentEmployeeProfileUrl"));
	}

	@Test
	void preparesNavigationGroupsAndUserHeaderDetails() {
		MenuService menuService = mock(MenuService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		NotificationRepository notificationRepository = mock(NotificationRepository.class);
		GlobalControllerAdvice advice = new GlobalControllerAdvice(
				menuService, userRepository, employeeRepository, notificationRepository);

		User user = new User();
		user.setId(5L);
		user.setUsername("ttobgay");
		user.setFirstname("Tshering");
		user.setLastname("Tobgay");
		Role role = new Role();
		role.setRoleName("ROLE_ADMIN");
		UserRoles userRole = new UserRoles();
		userRole.setRole(role);
		user.setUserRoles(Set.of(userRole));

		MenuDTO dashboard = new MenuDTO(1L, "Dashboard", "/dashboard/content");
		MenuDTO userManagement = new MenuDTO(2L, "User Management", "/user/list");
		MenuDTO goals = new MenuDTO(3L, "Goal Management", "/goals");
		MenuDTO reports = new MenuDTO(4L, "Reports & Analytics", "/reports");
		when(userRepository.findByUsername("ttobgay")).thenReturn(Optional.of(user));
		when(menuService.getMenusByUserId(5L))
				.thenReturn(List.of(dashboard, userManagement, goals, reports));

		ExtendedModelMap model = new ExtendedModelMap();
		advice.populateMenus(() -> "ttobgay", model);

		assertEquals("Tshering Tobgay", model.getAttribute("currentUserDisplayName"));
		assertEquals("TT", model.getAttribute("currentUserInitials"));
		assertEquals("Administrator", model.getAttribute("currentUserRole"));
		assertEquals("bi-grid-1x2", dashboard.getIcon());

		@SuppressWarnings("unchecked")
		List<GlobalControllerAdvice.NavigationGroup> groups =
				(List<GlobalControllerAdvice.NavigationGroup>) model.getAttribute("navigationGroups");
		assertEquals(List.of("My Area", "Administration", "Performance", "Insights"),
				groups.stream().map(GlobalControllerAdvice.NavigationGroup::label).toList());
	}

	@Test
	void unreadNotificationCountResolvesEmployeeByUsernameBeforeEmail() {
		MenuService menuService = mock(MenuService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		NotificationRepository notificationRepository = mock(NotificationRepository.class);
		GlobalControllerAdvice advice = new GlobalControllerAdvice(
				menuService, userRepository, employeeRepository, notificationRepository);

		User user = new User();
		user.setEmailAddress("shared@example.com");
		when(userRepository.findByUsername("employee01")).thenReturn(Optional.of(user));
		Employee employee = new Employee();
		employee.setId(42L);
		when(employeeRepository.findByEmployeeCodeIgnoreCase("employee01")).thenReturn(Optional.of(employee));
		when(notificationRepository.countByEmployeeIdAndInAppVisibleTrueAndIsReadFalse(42L)).thenReturn(3L);

		assertEquals(3L, advice.unreadNotificationCount(() -> "employee01"));
	}

	@Test
	void unreadNotificationCountResolvesEmployeeWithoutEmail() {
		MenuService menuService = mock(MenuService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		NotificationRepository notificationRepository = mock(NotificationRepository.class);
		GlobalControllerAdvice advice = new GlobalControllerAdvice(
				menuService, userRepository, employeeRepository, notificationRepository);

		User user = new User();
		when(userRepository.findByUsername("employee01")).thenReturn(Optional.of(user));
		Employee employee = new Employee();
		employee.setId(42L);
		when(employeeRepository.findByEmployeeCodeIgnoreCase("employee01")).thenReturn(Optional.of(employee));
		when(notificationRepository.countByEmployeeIdAndInAppVisibleTrueAndIsReadFalse(42L)).thenReturn(2L);

		assertEquals(2L, advice.unreadNotificationCount(() -> "employee01"));
	}

	@Test
	void unreadNotificationCountDoesNotFailWhenEmailMatchesMultipleEmployees() {
		MenuService menuService = mock(MenuService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		NotificationRepository notificationRepository = mock(NotificationRepository.class);
		GlobalControllerAdvice advice = new GlobalControllerAdvice(
				menuService, userRepository, employeeRepository, notificationRepository);

		User user = new User();
		user.setEmailAddress("shared@example.com");
		when(userRepository.findByUsername("unlinked-user")).thenReturn(Optional.of(user));
		when(employeeRepository.findByEmployeeCodeIgnoreCase("unlinked-user")).thenReturn(Optional.empty());
		when(employeeRepository.findAllByEmailIgnoreCase("shared@example.com"))
				.thenReturn(List.of(new Employee(), new Employee()));

		assertEquals(0L, advice.unreadNotificationCount(() -> "unlinked-user"));
	}
}
