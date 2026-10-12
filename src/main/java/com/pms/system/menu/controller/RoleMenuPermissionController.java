package com.pms.system.menu.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.menu.dto.RoleMenuPermissionDTO;
import com.pms.system.menu.dto.RoleMenuPermissionFormDTO;
import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.user.dto.RoleFrmBean;
import com.pms.system.user.entity.Role;
import com.pms.system.user.service.RoleServices;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/rmp") // role menu permission
public class RoleMenuPermissionController {

	// load the repo and services
	private final RoleServices roleServices;
	private final RoleMenuPermissionService roleMenuPermissionService;

	// display the form
	private static String DISPLAY_ROLE_MENU_PERMISSION_CONFIG_FORM = "menu/role-menu-permission-form";

	@GetMapping("/permission-config-form")
	public String showPermissionForm(@RequestParam(required = false) Long roleId, Model model) {

		log.info("load all the menu's");
		
		model.addAttribute("roles", roleServices.getRoles());

		for (RoleFrmBean role : roleServices.getRoles()) {
			log.info("Role :" + role.getRoleName());
		}

		RoleMenuPermissionFormDTO form = new RoleMenuPermissionFormDTO();

		if (roleId != null) {

			form.setRoleId(roleId);

			form.setPermissions(roleMenuPermissionService.getPermissionsByRole(roleId));

		}

		log.info("Role ID: {}", form.getRoleId());

		for (RoleMenuPermissionDTO permission : form.getPermissions()) {

			log.info("Permission ID: {}", permission.getId());
			log.info("Menu ID: {}", permission.getMenuId());
			log.info("Menu Name: {}", permission.getMenuName());
			log.info("Menu URL: {}", permission.getMenuUrl());

			log.info("Can View: {}", permission.getCanView());
			log.info("Can Create: {}", permission.getCanCreate());
			log.info("Can Edit: {}", permission.getCanEdit());
			log.info("Can Delete: {}", permission.getCanDelete());
			log.info("Can Submit: {}", permission.getCanSubmit());
			log.info("Can Approve: {}", permission.getCanApprove());
		}

		model.addAttribute("permissionForm", form);

		return DISPLAY_ROLE_MENU_PERMISSION_CONFIG_FORM;
	}

	@PostMapping("/save")
	public String savePermissions(@ModelAttribute("permissionForm") RoleMenuPermissionFormDTO form,
			RedirectAttributes redirectAttributes) {

		log.info("saving the menu permission");
		
		roleMenuPermissionService.savePermissions(form.getRoleId(), form.getPermissions());

		redirectAttributes.addFlashAttribute("successMessage", "Role permissions saved successfully.");

		return "redirect:/rmp/permission-config-form?roleId=" + form.getRoleId();
	}
}
