package com.pms.system.component;

import java.security.Principal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
	private static final String CURRENT_EMPLOYEE_PROFILE_URL = "currentEmployeeProfileUrl";
	private static final String NAVIGATION_GROUPS = "navigationGroups";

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
			model.addAttribute(CURRENT_EMPLOYEE_PROFILE_URL, null);
			model.addAttribute(NAVIGATION_GROUPS, List.of());
			return Collections.emptyList();
		}

		User user = userRepository.findByUsername(principal.getName()).orElse(null);

		if (user == null) {
			model.addAttribute(CURRENT_EMPLOYEE_PROFILE_URL, null);
			model.addAttribute("currentUserDisplayName", principal.getName());
			model.addAttribute("currentUserInitials", buildInitials(principal.getName()));
			model.addAttribute("currentUserRole", "User");
			model.addAttribute(NAVIGATION_GROUPS, List.of());
			return Collections.emptyList();
		}

		String displayName = buildDisplayName(user);
		model.addAttribute("currentUserDisplayName", displayName);
		model.addAttribute("currentUserInitials", buildInitials(displayName));
		model.addAttribute("currentUserRole", buildRoleDisplayName(user));

		List<MenuDTO> menus = menuService.getMenusByUserId(user.getId());
		if (menus == null) {
			menus = Collections.emptyList();
		}
		applyMenuIcons(menus);
		Employee employee = resolveEmployee(user, principal.getName());
		model.addAttribute(CURRENT_EMPLOYEE_PROFILE_URL,
				employee == null ? null : "/employees/" + employee.getId() + "/profile");
		if (employee == null) {
			if (containsEmployeeProfileLink(menus)) {
				log.warn("Cannot resolve an employee profile menu link for user '{}'.", principal.getName());
			}
			model.addAttribute(NAVIGATION_GROUPS, buildNavigationGroups(menus));
			return menus;
		}
		replaceEmployeeProfileLinks(menus, employee.getId());
		model.addAttribute(NAVIGATION_GROUPS, buildNavigationGroups(menus));
		return menus;
	}

	@ModelAttribute("unreadNotificationCount")
	public long unreadNotificationCount(Principal principal) {
		if (principal == null) {
			return 0;
		}
		User user = userRepository.findByUsername(principal.getName()).orElse(null);
		if (user == null) {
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

	private String buildInitials(String displayName) {
		if (displayName == null || displayName.isBlank()) {
			return "U";
		}
		String[] nameParts = displayName.trim().split("\\s+");
		String firstInitial = nameParts[0].substring(0, 1);
		String lastInitial = nameParts.length > 1
				? nameParts[nameParts.length - 1].substring(0, 1)
				: nameParts[0].substring(0, Math.min(2, nameParts[0].length()));
		return (firstInitial + lastInitial).toUpperCase(Locale.ROOT);
	}

	private String buildRoleDisplayName(User user) {
		if (user.getUserRoles() == null) {
			return "User";
		}
		return user.getUserRoles().stream()
				.map(userRole -> userRole == null || userRole.getRole() == null
						? null
						: userRole.getRole().getRoleName())
				.filter(roleName -> roleName != null && !roleName.isBlank())
				.sorted(Comparator.comparingInt(this::rolePriority)
						.thenComparing(String.CASE_INSENSITIVE_ORDER))
				.map(this::formatRoleName)
				.findFirst()
				.orElse("User");
	}

	private int rolePriority(String roleName) {
		String normalized = normalizeRoleName(roleName);
		if (normalized.contains("ADMIN")) {
			return 0;
		}
		return "USER".equals(normalized) ? 2 : 1;
	}

	private String formatRoleName(String roleName) {
		String normalized = normalizeRoleName(roleName);
		return switch (normalized) {
			case "ADMIN" -> "Administrator";
			case "HR_ADMIN", "HR_ADMINISTRATOR" -> "HR Administrator";
			case "SUPER_ADMIN" -> "Super Administrator";
			case "CHIEF_HR" -> "Chief HR";
			default -> java.util.Arrays.stream(normalized.split("_"))
					.filter(part -> !part.isBlank())
					.map(part -> part.substring(0, 1) + part.substring(1).toLowerCase(Locale.ROOT))
					.collect(java.util.stream.Collectors.joining(" "));
		};
	}

	private String normalizeRoleName(String roleName) {
		return roleName.trim().toUpperCase(Locale.ROOT).replaceFirst("^ROLE_", "");
	}

	private List<NavigationGroup> buildNavigationGroups(List<MenuDTO> menus) {
		Map<String, List<MenuDTO>> groupedMenus = new LinkedHashMap<>();
		groupedMenus.put("My Area", new ArrayList<>());
		groupedMenus.put("Administration", new ArrayList<>());
		groupedMenus.put("Performance", new ArrayList<>());
		groupedMenus.put("Insights", new ArrayList<>());

		for (MenuDTO menu : menus) {
			groupedMenus.get(navigationGroup(menu.getMenuName())).add(menu);
		}

		return groupedMenus.entrySet().stream()
				.filter(entry -> !entry.getValue().isEmpty())
				.map(entry -> new NavigationGroup(entry.getKey(), List.copyOf(entry.getValue())))
				.toList();
	}

	private String navigationGroup(String menuName) {
		String normalized = menuName == null ? "" : menuName.toLowerCase(Locale.ROOT);
		if (normalized.contains("dashboard") || normalized.contains("employee profile")
				|| normalized.contains("my area") || normalized.startsWith("my ")) {
			return "My Area";
		}
		if (normalized.contains("master") || normalized.contains("user")
				|| normalized.contains("admin") || normalized.contains("configuration")
				|| normalized.contains("permission")) {
			return "Administration";
		}
		if (normalized.contains("report") || normalized.contains("analytic")
				|| normalized.contains("notification") || normalized.contains("audit")
				|| normalized.contains("organization") || normalized.contains("chart")) {
			return "Insights";
		}
		return "Performance";
	}

	private void applyMenuIcons(List<MenuDTO> menus) {
		if (menus == null) {
			return;
		}
		for (MenuDTO menu : menus) {
			String icon = menu.getIcon();
			if (icon == null || icon.isBlank()) {
				menu.setIcon(defaultMenuIcon(menu.getMenuName()));
			} else {
				icon = icon.trim();
				if (icon.toLowerCase(Locale.ROOT).startsWith("bi ")) {
					icon = icon.substring(3).trim();
				}
				menu.setIcon(icon);
			}
			applyMenuIcons(menu.getChildren());
		}
	}

	private String defaultMenuIcon(String menuName) {
		String normalized = menuName == null ? "" : menuName.toLowerCase(Locale.ROOT);
		if (normalized.contains("dashboard")) {
			return "bi-grid-1x2";
		}
		if (normalized.contains("profile")) {
			return "bi-person";
		}
		if (normalized.contains("user")) {
			return "bi-people";
		}
		if (containsAny(normalized, "master", "configuration")) {
			return "bi-gear";
		}
		if (containsAny(normalized, "report", "analytic")) {
			return "bi-graph-up";
		}
		if (normalized.contains("notification")) {
			return "bi-bell";
		}
		if (normalized.contains("goal")) {
			return "bi-bullseye";
		}
		if (containsAny(normalized, "appraisal", "review")) {
			return "bi-clipboard-check";
		}
		if (normalized.contains("feedback")) {
			return "bi-chat-square-text";
		}
		if (containsAny(normalized, "organization", "chart")) {
			return "bi-diagram-3";
		}
		if (normalized.contains("performance")) {
			return "bi-layers";
		}
		return "bi-circle";
	}

	private boolean containsAny(String value, String... fragments) {
		return java.util.Arrays.stream(fragments).anyMatch(value::contains);
	}

	public record NavigationGroup(String label, List<MenuDTO> items) {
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
				menu.setMenuUrl(replaceEncodedIdPlaceholder(menuUrl).replace("{id}", employeeId.toString()));
			}
			replaceEmployeeProfileLinks(menu.getChildren(), employeeId);
		}
	}

	private boolean isEmployeeProfileUrl(String menuUrl) {
		if (menuUrl == null) {
			return false;
		}
		String normalizedUrl = replaceEncodedIdPlaceholder(menuUrl).toLowerCase(Locale.ROOT);
		return normalizedUrl.contains("/employees/{id}/profile");
	}

	private String replaceEncodedIdPlaceholder(String value) {
		String encodedPlaceholder = "%7Bid%7D";
		StringBuilder result = new StringBuilder(value.length());
		int skipUntil = 0;
		for (int index = 0; index < value.length(); index++) {
			if (index < skipUntil) {
				continue;
			}
			if (index + encodedPlaceholder.length() <= value.length()
					&& value.regionMatches(true, index, encodedPlaceholder, 0, encodedPlaceholder.length())) {
				result.append("{id}");
				skipUntil = index + encodedPlaceholder.length();
			} else {
				result.append(value.charAt(index));
			}
		}
		return result.toString();
	}
}