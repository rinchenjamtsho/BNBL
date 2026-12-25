package com.pms.system.menu.service;

import java.util.List;

import com.pms.system.menu.dto.RoleMenuPermissionDTO;

public interface RoleMenuPermissionService {

	List<RoleMenuPermissionDTO> getPermissionsByRole(Long roleId);

	void savePermissions(Long roleId, List<RoleMenuPermissionDTO> permissions);

	boolean hasMenu(String menuPath);

	boolean hasPermission(String username, String menuCode, String permissionCode);

}
