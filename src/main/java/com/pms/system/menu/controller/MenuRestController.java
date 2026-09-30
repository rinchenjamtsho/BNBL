package com.pms.system.menu.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.pms.system.menu.dto.MenuDTO;
import com.pms.system.menu.dto.RoleMenuDTO;
import com.pms.system.menu.entity.Menu;
import com.pms.system.menu.repository.MenuRepository;
import com.pms.system.menu.service.MenuService;
import com.pms.system.user.service.RoleMenuMapServices;
import com.pms.system.user.service.RoleMenuService;
import com.pms.system.user.service.UserRolesServices;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/api")
public class MenuRestController {

	// call repo
	private final MenuRepository _menuRepository;
	private final RoleMenuMapServices _roleMenuMapServices;
	private final MenuService _menuService;
	private final RoleMenuService _roleMenuService;
	private final UserRolesServices _userRolesServices;

	// get menu
	@GetMapping("/menu")
	public Map<String, Object> getMenusByRole(@RequestParam Long roleId) {

		log.info("@@@Calling the API getMenusByRole.....................");

		// 2️⃣ Fetch assigned menus for this role
		Set<Menu> assignedMenus = _roleMenuMapServices.getMenusByRole(roleId);

		_menuRepository.findAll();

		// 3️⃣ Convert to DTO tree
//		List<MenuDTO> menuTree = buildMenuTree(allMenus);
		List<MenuDTO> menuTree = _menuService.getAllMenusTree();

		// 4️⃣ Prepare response
		Map<String, Object> response = new HashMap<>();
		response.put("menus", menuTree);
		response.put("assignedMenuIds", assignedMenus.stream().map(Menu::getId).collect(Collectors.toList()));

		return response;
	}

	// save the menu map
	@PostMapping("/savemenu")
	public Map<String, String> saveRoleMenu(@RequestBody RoleMenuDTO dto) {

		log.info("@@@Calling the saveRoleMenu proc.................");

		Long roleId = dto.getRoleId();
		List<Long> menuIds = dto.getMenuIds() != null ? dto.getMenuIds() : new ArrayList<>();

		_roleMenuService.updateRoleMenus(roleId, menuIds);

		return Map.of("message", "Saved successfully");
	}

	@GetMapping("/user/{userId}/roles")
	@ResponseBody
	public List<Long> getUserRoles(@PathVariable Long userId) {

		log.info("@@@Calling theis proc getUserRoles....................");
		List<Long> lstRoles = _userRolesServices.getAssignedRoleIds(userId);

		for (Long lo : lstRoles) {
			System.out.println("@@Value of Roles:" + lo);
		}
		return lstRoles;
	}
}
