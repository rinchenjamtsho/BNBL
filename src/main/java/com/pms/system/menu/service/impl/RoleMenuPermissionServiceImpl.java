package com.pms.system.menu.service.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.menu.dto.RoleMenuPermissionDTO;
import com.pms.system.menu.entity.Menu;
import com.pms.system.menu.entity.RoleMenuPermission;
import com.pms.system.menu.mapper.RoleMenuPermissionMapper;
import com.pms.system.menu.repository.MenuRepository;
import com.pms.system.menu.repository.RoleMenuPermissionRepository;
import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.RoleMenuMapRepository;
import com.pms.system.user.repository.RoleRepository;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class RoleMenuPermissionServiceImpl implements RoleMenuPermissionService {

	private static final String EXECUTIVE_WEIGHT_CONFIG_PATH = "/system-config/executive-weights";
	private static final String SYSTEM_CONFIG_LIST_PATH = "/system-config/all";

	private final RoleMenuPermissionRepository permissionRepository;
	private final RoleRepository roleRepository;
	private final MenuRepository menuRepository;
	private final RoleMenuPermissionMapper permissionMapper;
	private final RoleMenuMapRepository roleMenuMapRepository;
	private final UserRepository userRepository;

	@Override
	@Transactional(readOnly = true)
	public List<RoleMenuPermissionDTO> getPermissionsByRole(Long roleId) {

		log.info("Get the menu and with permission");

		Role role = roleRepository.findById(roleId)
				.orElseThrow(() -> new RuntimeException("Role not found: " + roleId));

		/*
		 * Load ALL menus because the administrator must also see menus for which the
		 * role currently has no permission record.
		 */
		List<Menu> menus = menuRepository.findAll();

		List<RoleMenuPermission> existingPermissions = permissionRepository.findByRole_RoleId(roleId);

		Map<Long, RoleMenuPermission> permissionMap = existingPermissions.stream()
				.collect(Collectors.toMap(p -> p.getMenu().getId(), Function.identity()));

		List<RoleMenuPermissionDTO> result = new ArrayList<>();

		for (Menu menu : menus) {

			RoleMenuPermission existing = permissionMap.get(menu.getId());

			if (existing != null) {

				result.add(permissionMapper.toDto(existing));

			} else {

				/*
				 * No database record yet. Create an unchecked DTO for the screen.
				 */

				RoleMenuPermissionDTO dto = new RoleMenuPermissionDTO();

				dto.setRoleId(role.getRoleId());
				dto.setRoleName(role.getRoleName());

				dto.setMenuId(menu.getId());
				dto.setMenuName(menu.getMenuName());
				dto.setMenuUrl(menu.getMenuUrl());

				dto.setCanView(false);
				dto.setCanCreate(false);
				dto.setCanEdit(false);
				dto.setCanDelete(false);
				dto.setCanSubmit(false);
				dto.setCanApprove(false);

				result.add(dto);
			}
		}

		return result;
	}

	@Override
	@Transactional
	public void savePermissions(Long roleId, List<RoleMenuPermissionDTO> permissions) {

		if (roleId == null) {
			throw new IllegalArgumentException("Role ID is required.");
		}

		if (permissions == null || permissions.isEmpty()) {
			throw new IllegalArgumentException("No menu permissions were provided.");
		}

		// Get Role
		Role role = roleRepository.findById(roleId)
				.orElseThrow(() -> new RuntimeException("Role not found with ID: " + roleId));

		for (RoleMenuPermissionDTO dto : permissions) {

			if (dto.getMenuId() == null) {
				continue;
			}

			// Get Menu
			Menu menu = menuRepository.findById(dto.getMenuId())
					.orElseThrow(() -> new RuntimeException("Menu not found with ID: " + dto.getMenuId()));

			// Find existing permission for Role + Menu
			RoleMenuPermission permission = permissionRepository.findByRole_RoleIdAndMenu_Id(roleId, dto.getMenuId())
					.orElseGet(RoleMenuPermission::new);

			// Set relationships
			permission.setRole(role);
			permission.setMenu(menu);

			// Set permissions
			permission.setCanView(Boolean.TRUE.equals(dto.getCanView()));

			permission.setCanCreate(Boolean.TRUE.equals(dto.getCanCreate()));

			permission.setCanEdit(Boolean.TRUE.equals(dto.getCanEdit()));

			permission.setCanDelete(Boolean.TRUE.equals(dto.getCanDelete()));

			permission.setCanSubmit(Boolean.TRUE.equals(dto.getCanSubmit()));

			permission.setCanApprove(Boolean.TRUE.equals(dto.getCanApprove()));

			permissionRepository.save(permission);
		}
	}

	@Override
	@Transactional(readOnly = true)
	public boolean hasMenu(String menuPath) {
		return !findMenusForPath(menuPath).isEmpty();
	}

	@Override
	@Transactional(readOnly = true)
	public boolean hasPermission(String username, String menuCode, String permissionCode) {
		if (username == null || username.isBlank() || menuCode == null || menuCode.isBlank()
				|| permissionCode == null || permissionCode.isBlank()) {
			return false;
		}
		User user = userRepository.findByUsername(username).orElse(null);
		List<Menu> menus = findMenusForPath(menuCode);
		if (user == null || user.getUserRoles() == null || menus.isEmpty()) {
			return false;
		}
		Set<Long> matchedMenuIds = menus.stream()
				.map(Menu::getId)
				.filter(java.util.Objects::nonNull)
				.collect(java.util.stream.Collectors.toSet());
		if (matchedMenuIds.isEmpty()) {
			return false;
		}
		String requestedPermission = permissionCode.trim().toUpperCase(java.util.Locale.ROOT);
		if (hasAssignedMenu(user, matchedMenuIds) && isMenuActionPermission(requestedPermission)) {
			return true;
		}
		return user.getUserRoles().stream()
				.map(userRole -> userRole.getRole())
				.filter(java.util.Objects::nonNull)
				.map(Role::getRoleId)
				.filter(java.util.Objects::nonNull)
				.flatMap(roleId -> permissionRepository.findByRole_RoleId(roleId).stream())
				.filter(permission -> permission.getMenu() != null
						&& matchedMenuIds.contains(permission.getMenu().getId()))
				.anyMatch(permission -> hasPermissionFlag(permission, requestedPermission));
	}

	private boolean isMenuActionPermission(String permissionCode) {
		return switch (permissionCode) {
			case "VIEW", "READ", "CREATE", "EDIT", "UPDATE", "DELETE", "SUBMIT", "APPROVE" -> true;
			default -> false;
		};
	}

	private boolean hasAssignedMenu(User user, Set<Long> matchedMenuIds) {
		return user.getUserRoles().stream()
				.map(userRole -> userRole.getRole())
				.filter(java.util.Objects::nonNull)
				.map(Role::getRoleId)
				.filter(java.util.Objects::nonNull)
				.flatMap(roleId -> roleMenuMapRepository.findMenusByRoleId(roleId).stream())
				.map(Menu::getId)
				.anyMatch(matchedMenuIds::contains);
	}

	private List<Menu> findMenusForPath(String menuPath) {
		if (menuPath == null || menuPath.isBlank()) {
			return List.of();
		}
		String candidate = normalizeMenuCode(menuPath);
		candidate = switch (candidate.toLowerCase(java.util.Locale.ROOT)) {
			case "/menus/add" -> "/menus/menu-form";
			case "/api/menu", "/api/savemenu" -> "/menus/rolemenumap-form";
			default -> candidate;
		};
		if (EXECUTIVE_WEIGHT_CONFIG_PATH.equalsIgnoreCase(candidate)) {
			List<Menu> configMenus = new ArrayList<>();
			addMenus(configMenus, menuRepository.findAllByMenuUrl(candidate));
			addMenus(configMenus, menuRepository.findAllByMenuUrl(SYSTEM_CONFIG_LIST_PATH));
			if (!configMenus.isEmpty()) {
				return configMenus;
			}
		}
		List<Menu> exactMenus = menuRepository.findAllByMenuUrl(candidate);
		if (exactMenus != null && !exactMenus.isEmpty()) {
			return exactMenus;
		}
		List<Menu> templateMenus = findRouteTemplateMenus(candidate);
		if (!templateMenus.isEmpty()) {
			return templateMenus;
		}
		while (!candidate.isBlank() && !"/".equals(candidate)) {
			int lastSlash = candidate.lastIndexOf('/');
			if (lastSlash <= 0) {
				break;
			}
			candidate = candidate.substring(0, lastSlash);
			List<Menu> menus = menuRepository.findAllByMenuUrl(candidate);
			if (menus != null && !menus.isEmpty()) {
				return menus;
			}
		}
		return findRouteFamilyMenus(menuPath);
	}

	private void addMenus(List<Menu> target, List<Menu> additions) {
		if (additions == null) {
			return;
		}
		for (Menu addition : additions) {
			if (addition != null && target.stream()
					.noneMatch(menu -> java.util.Objects.equals(menu.getId(), addition.getId()))) {
				target.add(addition);
			}
		}
	}

	private List<Menu> findRouteTemplateMenus(String requestPath) {
		String normalizedRequestPath = normalizeMenuCode(requestPath);
		String[] requestSegments = normalizedRequestPath.split("/");
		return menuRepository.findAll().stream()
				.filter(menu -> menu.getMenuUrl() != null && !menu.getMenuUrl().isBlank())
				.filter(menu -> matchesRouteTemplate(normalizeMenuCode(menu.getMenuUrl()), requestSegments))
				.toList();
	}

	private boolean matchesRouteTemplate(String menuPath, String[] requestSegments) {
		String[] menuSegments = menuPath.split("/");
		if (menuSegments.length != requestSegments.length) {
			return false;
		}
		for (int index = 0; index < menuSegments.length; index++) {
			String menuSegment = menuSegments[index];
			boolean pathVariable = menuSegment.startsWith("{") && menuSegment.endsWith("}")
					&& menuSegment.length() > 2;
			if (!pathVariable && !menuSegment.equalsIgnoreCase(requestSegments[index])) {
				return false;
			}
		}
		return true;
	}

	private List<Menu> findRouteFamilyMenus(String menuPath) {
		String normalizedPath = normalizeMenuCode(menuPath);
		String[] pathSegments = normalizedPath.split("/");
		if (pathSegments.length < 2 || pathSegments[1].isBlank()) {
			return List.of();
		}
		String routeRoot = pathSegments[1];
		List<Menu> routeFamilyMenus = menuRepository.findAll().stream()
				.filter(menu -> menu.getMenuUrl() != null && !menu.getMenuUrl().isBlank())
				.filter(menu -> {
					String menuUrl = normalizeMenuCode(menu.getMenuUrl());
					String[] menuSegments = menuUrl.split("/");
					return menuSegments.length >= 2 && routeRoot.equals(menuSegments[1]);
				})
				.toList();
		List<Menu> listMenus = routeFamilyMenus.stream()
				.filter(menu -> ("/" + routeRoot + "/all").equals(normalizeMenuCode(menu.getMenuUrl())))
				.toList();
		if (!listMenus.isEmpty()) {
			return listMenus;
		}
		String fallbackMenuUrl = routeFamilyMenus.stream()
				.map(menu -> normalizeMenuCode(menu.getMenuUrl()))
				.min(Comparator.comparingInt((String url) -> url.split("/").length).thenComparing(url -> url))
				.orElse(null);
		if (fallbackMenuUrl == null) {
			return List.of();
		}
		return routeFamilyMenus.stream()
				.filter(menu -> fallbackMenuUrl.equals(normalizeMenuCode(menu.getMenuUrl())))
				.toList();
	}

	private boolean hasPermissionFlag(RoleMenuPermission permission, String permissionCode) {
		return switch (permissionCode) {
			case "VIEW", "READ" -> Boolean.TRUE.equals(permission.getCanView());
			case "CREATE" -> Boolean.TRUE.equals(permission.getCanCreate());
			case "EDIT", "UPDATE" -> Boolean.TRUE.equals(permission.getCanEdit());
			case "DELETE" -> Boolean.TRUE.equals(permission.getCanDelete());
			case "SUBMIT" -> Boolean.TRUE.equals(permission.getCanSubmit());
			case "APPROVE" -> Boolean.TRUE.equals(permission.getCanApprove());
			default -> false;
		};
	}

	private String normalizeMenuCode(String menuCode) {
		String normalized = menuCode.trim()
				.replaceAll("(?i)%7B([^/]+)%7D", "{$1}")
				.replaceAll("/{2,}", "/");
		if (normalized.length() > 1 && normalized.endsWith("/")) {
			normalized = normalized.substring(0, normalized.length() - 1);
		}
		return normalized;
	}

}
