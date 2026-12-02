package com.pms.system.component;

import java.security.Principal;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.pms.system.pms.entity.Employee;
import com.pms.system.menu.dto.MenuDTO;
import com.pms.system.menu.service.MenuService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.NotificationRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

@ControllerAdvice
public class GlobalControllerAdvice {

	private static final Logger log = LoggerFactory.getLogger(GlobalControllerAdvice.class);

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
	public List<MenuDTO> populateMenus(Principal principal, Model model) {

		if (principal == null) {
			model.addAttribute("currentEmployeeProfileUrl", null);
			return Collections.emptyList();
		}

		User user = userRepository.findByUsername(principal.getName()).orElse(null);

		if (user == null) {
			model.addAttribute("currentEmployeeProfileUrl", null);
			return Collections.emptyList();
		}

		model.addAttribute("currentUserDisplayName", buildDisplayName(user));

		List<MenuDTO> menus = menuService.getMenusByUserId(user.getId());
		Employee employee = resolveEmployee(user, principal.getName());
		model.addAttribute("currentEmployeeProfileUrl",
				employee == null ? null : "/employees/" + employee.getId() + "/profile");
		if (employee == null) {
			if (containsEmployeeProfileLink(menus)) {
				log.warn("Cannot resolve an employee profile menu link for user '{}'.", principal.getName());
			}
			return menus;
		}
		replaceEmployeeProfileLinks(menus, employee.getId());
		return menus;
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
		Employee employee = resolveEmployee(user, principal.getName());
		return employee == null ? 0
				: notificationRepository.countByEmployeeIdAndInAppVisibleTrueAndIsReadFalse(employee.getId());
	}

	private String buildDisplayName(User user) {
		String fullName = java.util.stream.Stream.of(user.getFirstname(), user.getMiddlename(), user.getLastname())
				.filter(part -> part != null && !part.isBlank())
				.map(String::trim)
				.collect(java.util.stream.Collectors.joining(" "));
		return fullName.isEmpty() ? user.getUsername() : fullName;
	}

	private Employee resolveEmployee(User user, String username) {
		Employee employee = employeeRepository.findByEmployeeCodeIgnoreCase(username.trim()).orElse(null);
		if (employee != null) {
			return employee;
		}
		if (user.getEmailAddress() != null && !user.getEmailAddress().isBlank()) {
			List<Employee> emailMatches = employeeRepository.findAllByEmailIgnoreCase(user.getEmailAddress().trim());
			if (emailMatches.size() == 1) {
				return emailMatches.get(0);
			}
			if (emailMatches.size() > 1) {
				log.warn("Cannot uniquely resolve an employee for user '{}': the email matches {} employee records.",
						username, emailMatches.size());
			}
		}
		return null;
	}

	private boolean containsEmployeeProfileLink(List<MenuDTO> menus) {
		if (menus == null) {
			return false;
		}
		return menus.stream().anyMatch(menu -> isEmployeeProfileUrl(menu.getMenuUrl())
				|| containsEmployeeProfileLink(menu.getChildren()));
	}

	private void replaceEmployeeProfileLinks(List<MenuDTO> menus, Long employeeId) {
		if (menus == null) {
			return;
		}
		for (MenuDTO menu : menus) {
			String menuUrl = menu.getMenuUrl();
			if (isEmployeeProfileUrl(menuUrl)) {
				menu.setMenuUrl(menuUrl.replaceAll("(?i)%7Bid%7D", "{id}")
						.replaceAll("\\{id\\}", employeeId.toString()));
			}
			replaceEmployeeProfileLinks(menu.getChildren(), employeeId);
		}
	}

	private boolean isEmployeeProfileUrl(String menuUrl) {
		if (menuUrl == null) {
			return false;
		}
		String normalizedUrl = menuUrl.replaceAll("(?i)%7Bid%7D", "{id}")
				.toLowerCase(Locale.ROOT);
		return normalizedUrl.contains("/employees/{id}/profile");
	}
}