package com.pms.system.master.controller;

import java.security.Principal;
import java.util.Set;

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
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.RoleRepository;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/goal-sheet-permissions")
public class GoalSheetPermissionController {

	private final GoalSheetPermissionService permissionService;
	private final UserRepository userRepository;
	private final RoleRepository roleRepository;

	@GetMapping
	public String list(Model model, Principal principal) {
		User user = requirePermissionAdministrator(principal);
		model.addAttribute("roles", roleRepository.findAll().stream()
				.sorted(java.util.Comparator.comparing(Role::getRoleName,
						java.util.Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
				.toList());
		model.addAttribute("authorizedRoleIds", permissionService.getAuthorizedRoleIds());
		model.addAttribute("canManage", permissionService.canManagePermissions(user));
		return "master/goal-sheet-permission-list";
	}

	@PostMapping
	public String save(@RequestParam(name = "roleIds", required = false) Set<Long> roleIds,
			Principal principal, RedirectAttributes redirectAttributes) {
		requirePermissionAdministrator(principal);
		try {
			permissionService.updateAuthorizedRoles(roleIds);
			redirectAttributes.addFlashAttribute("successMessage",
					"Goal-sheet creation permissions were updated.");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/goal-sheet-permissions";
	}

	private User requirePermissionAdministrator(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to manage permissions.");
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		if (!permissionService.canManagePermissions(user)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only an administrator, HR administrator, or Chief HR can manage goal-sheet permissions.");
		}
		return user;
	}
}
