package com.pms.system.master.service.impl;

import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.goalsheet.ExecutiveGoalSheetRole;
import com.pms.system.master.service.ExecutiveGoalSheetSetterService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.ExecutiveGoalSheetSetter;
import com.pms.system.pms.repository.ExecutiveGoalSheetSetterRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.RoleRepository;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class ExecutiveGoalSheetSetterServiceImpl implements ExecutiveGoalSheetSetterService {

	private final ExecutiveGoalSheetSetterRepository setterRepository;
	private final RoleRepository roleRepository;
	private final UserRepository userRepository;

	@Override
	@Transactional(readOnly = true)
	public List<ExecutiveGoalSheetSetter> getAll() {
		return setterRepository.findAll().stream()
				.sorted(java.util.Comparator.comparing(ExecutiveGoalSheetSetter::getExecutiveRole,
						String.CASE_INSENSITIVE_ORDER))
				.toList();
	}

	@Override
	public void save(Long setterRoleId, List<String> executiveRoles) {
		if (setterRoleId == null || executiveRoles == null || executiveRoles.isEmpty()
				|| executiveRoles.stream().anyMatch(role -> role == null || role.isBlank())) {
			throw new IllegalArgumentException("Select a setter role and at least one executive role.");
		}
		Role setterRole = roleRepository.findById(setterRoleId)
				.orElseThrow(() -> new IllegalArgumentException("Select a valid setter role."));
		List<Role> selectedRoles = new LinkedHashSet<>(executiveRoles).stream()
				.map(roleName -> roleRepository.findByRoleName(roleName)
						.orElseThrow(() -> new IllegalArgumentException("Select valid executive roles.")))
				.toList();
		for (Role executiveRole : selectedRoles) {
			ExecutiveGoalSheetSetter mapping = setterRepository.findByExecutiveRole(executiveRole.getRoleName())
					.orElseGet(ExecutiveGoalSheetSetter::new);
			mapping.setSetterRoleId(setterRole.getRoleId());
			mapping.setExecutiveRole(executiveRole.getRoleName());
			setterRepository.save(mapping);
		}
	}

	@Override
	public void delete(Long id) {
		if (id == null || !setterRepository.existsById(id)) {
			throw new IllegalArgumentException("The selected goal-sheet setter configuration no longer exists.");
		}
		setterRepository.deleteById(id);
	}

	@Override
	@Transactional(readOnly = true)
	public boolean canSetFor(User user, Employee employee) {
		if (user == null || employee == null || user.getUserRoles() == null) {
			return false;
		}
		Set<Long> userRoleIds = user.getUserRoles().stream()
				.map(userRole -> userRole.getRole())
				.filter(java.util.Objects::nonNull)
				.map(Role::getRoleId)
				.filter(java.util.Objects::nonNull)
				.collect(java.util.stream.Collectors.toSet());
		return setterRepository.findAll().stream()
				.filter(mapping -> userRoleIds.contains(mapping.getSetterRoleId()))
				.anyMatch(mapping -> matchesConfiguredRole(mapping.getExecutiveRole(), employee));
	}

	@Override
	@Transactional(readOnly = true)
	public boolean canSetAny(User user) {
		if (user == null || user.getUserRoles() == null) {
			return false;
		}
		Set<Long> userRoleIds = user.getUserRoles().stream()
				.map(userRole -> userRole.getRole())
				.filter(java.util.Objects::nonNull)
				.map(Role::getRoleId)
				.filter(java.util.Objects::nonNull)
				.collect(java.util.stream.Collectors.toSet());
		return setterRepository.findAll().stream()
				.anyMatch(mapping -> userRoleIds.contains(mapping.getSetterRoleId()));
	}

	@Override
	@Transactional(readOnly = true)
	public boolean canSetForUsername(String username, Employee employee) {
		if (username == null || username.isBlank()) {
			return false;
		}
		return userRepository.findByUsername(username)
				.map(user -> canSetFor(user, employee))
				.orElse(false);
	}

	private boolean matchesConfiguredRole(String configuredRoleName, Employee employee) {
		if (configuredRoleName == null || employee == null) {
			return false;
		}
		ExecutiveGoalSheetRole executiveCategory = ExecutiveGoalSheetRole.fromValue(configuredRoleName)
				.or(() -> ExecutiveGoalSheetRole.fromRoleName(configuredRoleName))
				.orElse(null);
		if (executiveCategory != null) {
			return ExecutiveGoalSheetRole.fromEmployee(employee)
					.map(executiveCategory::equals)
					.orElse(false);
		}
		String normalizedRole = normalizeRoleName(configuredRoleName);
		return normalizedRole.equals(normalizeRoleName(employee.getPositionJobTitle()))
				|| normalizedRole.equals(normalizeRoleName(employee.getDesignationCode()));
	}

	private String normalizeRoleName(String roleName) {
		return roleName == null ? "" : roleName.trim().toUpperCase(java.util.Locale.ROOT)
				.replaceFirst("^ROLE_", "")
				.replaceAll("[\\s-]+", "_");
	}
}
