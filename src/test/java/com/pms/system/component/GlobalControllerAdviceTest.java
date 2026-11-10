package com.pms.system.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.menu.dto.MenuDTO;
import com.pms.system.menu.service.MenuService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.repository.NotificationRepository;
import com.pms.system.user.entity.User;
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
}
