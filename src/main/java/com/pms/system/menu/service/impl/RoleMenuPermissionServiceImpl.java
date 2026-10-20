package com.pms.system.menu.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import com.pms.system.user.repository.RoleRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class RoleMenuPermissionServiceImpl implements RoleMenuPermissionService {

	private final RoleMenuPermissionRepository permissionRepository;
	private final RoleRepository roleRepository;
	private final MenuRepository menuRepository;
	private final RoleMenuPermissionMapper permissionMapper;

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
	public boolean hasPermission(String username, String menuCode, String permissionCode) {
		// TODO Auto-generated method stub
		return false;
	}

}
