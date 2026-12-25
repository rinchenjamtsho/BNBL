package com.pms.system.master.controller;

import java.security.Principal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.goalsheet.ExecutiveGoalSheetRole;
import com.pms.system.master.service.ExecutiveGoalSheetSetterService;
import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.pms.entity.ExecutiveGoalSheetSetter;
import com.pms.system.user.entity.Role;
import com.pms.system.user.repository.RoleRepository;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/executive-goal-sheet-setters")
public class ExecutiveGoalSheetSetterController {

	private static final String MENU_PATH = "/executive-goal-sheet-setters";

	private final ExecutiveGoalSheetSetterService setterService;
	private final RoleMenuPermissionService roleMenuPermissionService;
	private final RoleRepository roleRepository;

	@GetMapping
	public String list(Model model, Principal principal) {
		requireMenuPermission(principal, "VIEW");
		model.addAttribute("canCreateConfiguration", hasMenuPermission(principal, "CREATE"));
		model.addAttribute("canEditConfiguration", hasMenuPermission(principal, "EDIT"));
		model.addAttribute("canDeleteConfiguration", hasMenuPermission(principal, "DELETE"));
		List<Role> allRoles = roleRepository.findAll();
		model.addAttribute("roles", allRoles.stream()
				.filter(role -> role.getRoleId() != null && role.getRoleName() != null)
				.sorted(Comparator.comparing(Role::getRoleName, String.CASE_INSENSITIVE_ORDER))
				.toList());
		model.addAttribute("executiveRoles", allRoles.stream()
				.filter(role -> role.getRoleId() != null && role.getRoleName() != null)
				.sorted(Comparator.comparing(Role::getRoleName, String.CASE_INSENSITIVE_ORDER))
				.toList());
		model.addAttribute("configurations", setterService.getAll());
		return "master/executive-goal-sheet-setter-list";
	}

	@PostMapping
	public String save(@RequestParam Long setterRoleId, @RequestParam(required = false) List<Long> executiveRoleIds,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireMenuPermission(principal, "CREATE", "EDIT");
		try {
			if (executiveRoleIds == null || executiveRoleIds.isEmpty()
					|| executiveRoleIds.stream().anyMatch(java.util.Objects::isNull)) {
				throw new IllegalArgumentException("Select at least one executive role.");
			}
			List<Long> selectedIds = new LinkedHashSet<>(executiveRoleIds).stream().toList();
			List<Role> selectedRoles = new ArrayList<>();
			roleRepository.findAllById(selectedIds).forEach(selectedRoles::add);
			if (selectedRoles.size() != selectedIds.size()) {
				throw new IllegalArgumentException("Select valid executive roles.");
			}
			setterService.save(setterRoleId,
					selectedRoles.stream().map(Role::getRoleName).toList());
			redirectAttributes.addFlashAttribute("successMessage",
					"Goal-sheet setter role was configured for "
							+ selectedRoles.stream().map(Role::getRoleName)
									.map(this::roleDisplayName).collect(java.util.stream.Collectors.joining(", "))
							+ ".");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/executive-goal-sheet-setters";
	}

	@PostMapping("/delete")
	public String delete(@RequestParam Long id, Principal principal, RedirectAttributes redirectAttributes) {
		requireMenuPermission(principal, "DELETE");
		try {
			setterService.delete(id);
			redirectAttributes.addFlashAttribute("successMessage", "Goal-sheet setter configuration was removed.");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/executive-goal-sheet-setters";
	}

	private void requireMenuPermission(Principal principal, String... permissionCodes) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
					"Sign in to access executive goal-sheet setter configuration.");
		}
		if (!hasMenuPermission(principal, permissionCodes)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Your role does not have the required menu permission for executive goal-sheet setter configuration.");
		}
	}

	private boolean hasMenuPermission(Principal principal, String... permissionCodes) {
		if (principal == null || permissionCodes == null) {
			return false;
		}
		for (String permissionCode : permissionCodes) {
			if (roleMenuPermissionService.hasPermission(principal.getName(), MENU_PATH, permissionCode)) {
				return true;
			}
		}
		return false;
	}

	public String roleDisplayName(String roleName) {
		if (roleName == null || roleName.isBlank()) {
			return "Unnamed role";
		}
		String roleCode = roleName.trim().replaceFirst("(?i)^ROLE_", "").toUpperCase(Locale.ROOT);
		return Arrays.stream(roleCode.replace('_', ' ').replace('-', ' ').toLowerCase(Locale.ROOT).split("\\s+"))
				.filter(word -> !word.isBlank())
				.map(word -> switch (word) {
					case "hr", "ceo", "erp", "it" -> word.toUpperCase(Locale.ROOT);
					default -> Character.toUpperCase(word.charAt(0)) + word.substring(1);
				})
				.collect(java.util.stream.Collectors.joining(" "));
	}

	public String setterRoleName(ExecutiveGoalSheetSetter mapping) {
		return roleRepository.findById(mapping.getSetterRoleId())
				.map(Role::getRoleName)
				.map(this::roleDisplayName)
				.orElse("Removed role");
	}

	public String executiveRoleName(ExecutiveGoalSheetSetter mapping) {
		return roleRepository.findByRoleName(mapping.getExecutiveRole())
				.map(Role::getRoleName)
				.map(this::roleDisplayName)
				.orElseGet(() -> ExecutiveGoalSheetRole.fromValue(mapping.getExecutiveRole())
						.map(ExecutiveGoalSheetRole::getDisplayName)
						.orElse(mapping.getExecutiveRole()));
	}
}