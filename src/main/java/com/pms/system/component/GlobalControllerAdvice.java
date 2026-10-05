package com.pms.system.component;

import java.security.Principal;
import java.util.Collections;
import java.util.List;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.pms.system.menu.dto.MenuDTO;
import com.pms.system.menu.service.MenuService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.NotificationRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

@ControllerAdvice
public class GlobalControllerAdvice {

	private final MenuService menuService;
	private final UserRepository userRepository;
	private final EmployeeRepository employeeRepository;
	private final NotificationRepository notificationRepository;

	public GlobalControllerAdvice(MenuService menuService, UserRepository userRepository,
			EmployeeRepository employeeRepository, NotificationRepository notificationRepository) {

		this.menuService = menuService;
		this.userRepository = userRepository;
		this.employeeRepository = employeeRepository;
		this.notificationRepository = notificationRepository;
	}

	@ModelAttribute("menus")
	public List<MenuDTO> populateMenus(Principal principal) {

		if (principal == null) {
			return Collections.emptyList();
		}

		User user = userRepository.findByUsername(principal.getName()).orElse(null);

		if (user == null) {
			return Collections.emptyList();
		}

		return menuService.getMenusByUserId(user.getId());
	}

	@ModelAttribute("unreadNotificationCount")
	public long unreadNotificationCount(Principal principal) {
		if (principal == null) {
			return 0;
		}
		User user = userRepository.findByUsername(principal.getName()).orElse(null);
		if (user == null || user.getEmailAddress() == null || user.getEmailAddress().isBlank()) {
			return 0;
		}
		return employeeRepository.findByEmailIgnoreCase(user.getEmailAddress().trim())
				.map(employee -> notificationRepository.countByEmployeeIdAndIsReadFalse(employee.getId()))
				.orElse(0L);
	}
}