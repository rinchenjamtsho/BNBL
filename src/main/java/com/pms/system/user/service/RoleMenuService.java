package com.pms.system.user.service;

import java.util.List;
import java.util.Set;

import com.pms.system.user.entity.Role;

public interface RoleMenuService {

	Role assignMenusToRole(Long roleId, List<Long> menuIds);

	Role updateRoleMenus(Long roleId, List<Long> menuIds);

	/* Role removeMenusFromRole(Long roleId, List<Long> menuIds); */
}
