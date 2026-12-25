package com.pms.system.master.controller;

import java.security.Principal;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.master.service.GoalSheetPermissionService;
import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.user.entity.Role;
import com.pms.system.user.repository.RoleRepository;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/goal-sheet-permissions")
public class GoalSheetPermissionController {

	private static final String MENU_PATH = "/goal-sheet-permissions";

	private final GoalSheetPermissionService permissionService;
	private final RoleMenuPermissionService roleMenuPermissionService;
	private final RoleRepository roleRepository;

	@GetMapping
	public String list(Model model, Principal principal) {
		requireMenuPermission(principal, "VIEW");
		var roles = roleRepository.findAll().stream()
				.sorted(java.util.Comparator.comparing(Role::getRoleName,
						java.util.Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
				.toList();
		model.addAttribute("roles", roles);
		model.addAttribute("roleDisplayNames", roles.stream()
				.collect(Collectors.toMap(Role::getRoleId, role -> displayName(role.getRoleName()))));
		model.addAttribute("roleCodes", roles.stream()
				.collect(Collectors.toMap(Role::getRoleId, role -> roleCode(role.getRoleName()))));
		model.addAttribute("authorizedRoleIds", permissionService.getAuthorizedRoleIds());
		model.addAttribute("canManage",
				hasMenuPermission(principal, "CREATE") || hasMenuPermission(principal, "EDIT"));
		return "master/goal-sheet-permission-list";
	}

	private String roleCode(String roleName) {
		if (roleName == null || roleName.isBlank()) {
			return "";
		}
		return roleName.trim().replaceFirst("(?i)^ROLE_", "").toUpperCase(Locale.ROOT);
	}

	private String displayName(String roleName) {
		String code = roleCode(roleName);
		if (code.isBlank()) {
			return "Unnamed role";
		}
		return Arrays.stream(code.replace('_', ' ').replace('-', ' ').toLowerCase(Locale.ROOT).split("\\s+"))
				.map(word -> switch (word) {
					case "hr", "ceo", "erp", "it", "360" -> word.toUpperCase(Locale.ROOT);
					default -> Character.toUpperCase(word.charAt(0)) + word.substring(1);
				})
				.collect(Collectors.joining(" "));
	}

	@PostMapping
	public String save(@RequestParam(name = "roleIds", required = false) Set<Long> roleIds,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireMenuPermission(principal, "CREATE", "EDIT");
		try {
			permissionService.updateAuthorizedRoles(roleIds);
			redirectAttributes.addFlashAttribute("successMessage",
					"Goal-sheet creation permissions were updated.");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/goal-sheet-permissions";
	}

	private void requireMenuPermission(Principal principal, String... permissionCodes) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to manage permissions.");
		}
		boolean allowed = java.util.Arrays.stream(permissionCodes)
				.anyMatch(permission -> hasMenuPermission(principal, permission));
		if (!allowed) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Your role does not have the required menu permission for goal-sheet permissions.");
		}
	}

	private boolean hasMenuPermission(Principal principal, String permissionCode) {
		return principal != null
				&& roleMenuPermissionService.hasPermission(principal.getName(), MENU_PATH, permissionCode);
	}
}
