package com.pms.system.master.service.impl;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.master.service.GoalSheetPermissionService;
import com.pms.system.pms.entity.GoalSheetPermission;
import com.pms.system.pms.repository.GoalSheetPermissionRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.RoleRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class GoalSheetPermissionServiceImpl implements GoalSheetPermissionService {

	private final GoalSheetPermissionRepository permissionRepository;
	private final RoleRepository roleRepository;

	@Override
	@Transactional(readOnly = true)
	public boolean canCreateGoalSheet(User user) {
		if (user == null || user.getUserRoles() == null) {
			return false;
		}
		return user.getUserRoles().stream()
				.map(userRole -> userRole.getRole())
				.filter(java.util.Objects::nonNull)
				.anyMatch(role -> isPrivileged(role.getRoleName())
						|| permissionRepository.findByRoleId(role.getRoleId())
								.map(GoalSheetPermission::isCanCreateGoalSheet).orElse(false));
	}

	@Override
	@Transactional(readOnly = true)
	public Set<Long> getAuthorizedRoleIds() {
		return permissionRepository.findAll().stream()
				.filter(GoalSheetPermission::isCanCreateGoalSheet)
				.map(GoalSheetPermission::getRoleId)
				.collect(Collectors.toSet());
	}

	@Override
	public void updateAuthorizedRoles(Set<Long> roleIds) {
		Set<Long> selectedIds = roleIds == null ? Set.of() : new HashSet<>(roleIds);
		Set<Long> knownIds = roleRepository.findAllById(selectedIds).stream()
				.map(Role::getRoleId)
				.collect(Collectors.toSet());
		if (!knownIds.equals(selectedIds)) {
			throw new IllegalArgumentException("One or more selected roles no longer exist.");
		}
		for (Role role : roleRepository.findAll()) {
			GoalSheetPermission permission = permissionRepository.findByRoleId(role.getRoleId())
					.orElseGet(GoalSheetPermission::new);
			permission.setRoleId(role.getRoleId());
			permission.setCanCreateGoalSheet(selectedIds.contains(role.getRoleId()));
			permissionRepository.save(permission);
		}
	}

	@Override
	@Transactional(readOnly = true)
	public boolean canManagePermissions(User user) {
		return user != null && user.getUserRoles() != null && user.getUserRoles().stream()
				.map(userRole -> userRole.getRole())
				.filter(java.util.Objects::nonNull)
				.map(Role::getRoleName)
				.anyMatch(this::isPermissionManager);
	}

	private boolean isPrivileged(String roleName) {
		return isPermissionAdministrator(roleName)
				|| Set.of("APPROVER", "OSM", "CHIEF_HR").contains(normalize(roleName));
	}

	private boolean isPermissionAdministrator(String roleName) {
		String normalized = normalize(roleName);
		return "ADMIN".equals(normalized) || "HR_ADMIN".equals(normalized)
				|| "HR_ADMINISTRATOR".equals(normalized);
	}

	private boolean isPermissionManager(String roleName) {
		return isPermissionAdministrator(roleName) || "CHIEF_HR".equals(normalize(roleName));
	}

	private String normalize(String roleName) {
		return roleName == null ? "" : roleName.trim().toUpperCase().replaceFirst("^ROLE_", "");
	}
}
