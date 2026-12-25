package com.pms.system.master.service;

import java.util.Set;

import com.pms.system.user.entity.User;

public interface GoalSheetPermissionService {

	boolean canCreateGoalSheet(User user);

	Set<Long> getAuthorizedRoleIds();

	void updateAuthorizedRoles(Set<Long> roleIds);

	boolean canManagePermissions(User user);
}
