package com.pms.system.master.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.pms.system.goalsheet.ExecutiveGoalSheetRole;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.ExecutiveGoalSheetSetter;
import com.pms.system.pms.repository.ExecutiveGoalSheetSetterRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.RoleRepository;
import com.pms.system.user.repository.UserRepository;

import org.mockito.Mockito;

class ExecutiveGoalSheetSetterConfigurationTest {

	@Test
	void savesAnyRoleSelectedFromRoleTableAsAnExecutiveTarget() {
		ExecutiveGoalSheetSetterRepository mappings = Mockito.mock(ExecutiveGoalSheetSetterRepository.class);
		RoleRepository roles = Mockito.mock(RoleRepository.class);
		UserRepository users = Mockito.mock(UserRepository.class);
		ExecutiveGoalSheetSetterServiceImpl service = new ExecutiveGoalSheetSetterServiceImpl(mappings, roles, users);

		Role setterRole = new Role();
		setterRole.setRoleId(20L);
		Role executiveRole = new Role();
		executiveRole.setRoleName("ROLE_MANAGER");
		Role secondExecutiveRole = new Role();
		secondExecutiveRole.setRoleName("ROLE_ANALYST");
		when(roles.findById(20L)).thenReturn(java.util.Optional.of(setterRole));
		when(roles.findByRoleName("ROLE_MANAGER")).thenReturn(java.util.Optional.of(executiveRole));
		when(roles.findByRoleName("ROLE_ANALYST")).thenReturn(java.util.Optional.of(secondExecutiveRole));
		when(mappings.findByExecutiveRole("ROLE_MANAGER")).thenReturn(java.util.Optional.empty());
		when(mappings.findByExecutiveRole("ROLE_ANALYST")).thenReturn(java.util.Optional.empty());

		service.save(20L, List.of("ROLE_MANAGER", "ROLE_ANALYST"));

		ArgumentCaptor<ExecutiveGoalSheetSetter> saved = ArgumentCaptor.forClass(ExecutiveGoalSheetSetter.class);
		verify(mappings, Mockito.times(2)).save(saved.capture());
		assertTrue(saved.getAllValues().stream()
				.map(ExecutiveGoalSheetSetter::getExecutiveRole)
				.collect(java.util.stream.Collectors.toSet())
				.containsAll(List.of("ROLE_MANAGER", "ROLE_ANALYST")));
	}

	@Test
	void onlyConfiguredRoleCanSetItsExecutiveCategory() {
		ExecutiveGoalSheetSetterRepository mappings = Mockito.mock(ExecutiveGoalSheetSetterRepository.class);
		RoleRepository roles = Mockito.mock(RoleRepository.class);
		UserRepository users = Mockito.mock(UserRepository.class);
		ExecutiveGoalSheetSetterServiceImpl service = new ExecutiveGoalSheetSetterServiceImpl(mappings, roles, users);

		ExecutiveGoalSheetSetter mapping = new ExecutiveGoalSheetSetter();
		mapping.setSetterRoleId(20L);
		mapping.setExecutiveRole("ROLE_DIRECTOR");
		ExecutiveGoalSheetSetter managerMapping = new ExecutiveGoalSheetSetter();
		managerMapping.setSetterRoleId(20L);
		managerMapping.setExecutiveRole("ROLE_MANAGER");
		when(mappings.findAll()).thenReturn(List.of(mapping, managerMapping));

		Role configuredRole = new Role();
		configuredRole.setRoleId(20L);
		Role otherRole = new Role();
		otherRole.setRoleId(21L);
		User configuredUser = new User();
		configuredUser.addRole(configuredRole);
		User otherUser = new User();
		otherUser.addRole(otherRole);

		Employee director = new Employee();
		director.setPositionJobTitle("Regional Director");
		Employee manager = new Employee();
		manager.setPositionJobTitle("Manager");
		Employee chief = new Employee();
		chief.setPositionJobTitle("Division Chief");

		assertTrue(service.canSetFor(configuredUser, director));
		assertTrue(service.canSetFor(configuredUser, manager));
		assertFalse(service.canSetFor(otherUser, director));
		assertFalse(service.canSetFor(configuredUser, chief));
	}

	@Test
	void configuredChiefRoleIncludesAllChiefPositionTitles() {
		ExecutiveGoalSheetSetterRepository mappings = Mockito.mock(ExecutiveGoalSheetSetterRepository.class);
		RoleRepository roles = Mockito.mock(RoleRepository.class);
		UserRepository users = Mockito.mock(UserRepository.class);
		ExecutiveGoalSheetSetterServiceImpl service = new ExecutiveGoalSheetSetterServiceImpl(mappings, roles, users);

		ExecutiveGoalSheetSetter mapping = new ExecutiveGoalSheetSetter();
		mapping.setSetterRoleId(20L);
		mapping.setExecutiveRole("ROLE_CHIEF_HR");
		when(mappings.findAll()).thenReturn(List.of(mapping));

		Role configuredRole = new Role();
		configuredRole.setRoleId(20L);
		User configuredUser = new User();
		configuredUser.addRole(configuredRole);

		Employee divisionChief = new Employee();
		divisionChief.setPositionJobTitle("Division Chief");
		Employee chiefFinancialOfficer = new Employee();
		chiefFinancialOfficer.setPositionJobTitle("Chief Financial Officer");
		Employee director = new Employee();
		director.setPositionJobTitle("Finance Director");

		assertTrue(service.canSetFor(configuredUser, divisionChief));
		assertTrue(service.canSetFor(configuredUser, chiefFinancialOfficer));
		assertFalse(service.canSetFor(configuredUser, director));
	}

	@Test
	void identifiesChiefDirectorAndCeoWithoutMatchingChiefHrAsCeo() {
		assertTrue(ExecutiveGoalSheetRole.fromDesignation("Division Chief").orElseThrow()
				== ExecutiveGoalSheetRole.CHIEF);
		assertTrue(ExecutiveGoalSheetRole.fromDesignation("Director of Finance").orElseThrow()
				== ExecutiveGoalSheetRole.DIRECTOR);
		assertTrue(ExecutiveGoalSheetRole.fromDesignation("Chief Executive Officer").orElseThrow()
				== ExecutiveGoalSheetRole.CEO);
		assertFalse(ExecutiveGoalSheetRole.fromDesignation("Chief HR Officer").orElseThrow()
				== ExecutiveGoalSheetRole.CEO);
	}

	@Test
	void mapsOnlyExecutiveRoleNamesFromRoleTable() {
		assertTrue(ExecutiveGoalSheetRole.fromRoleName("ROLE_CHIEF").orElseThrow()
				== ExecutiveGoalSheetRole.CHIEF);
		assertTrue(ExecutiveGoalSheetRole.fromRoleName("ROLE_DIRECTOR").orElseThrow()
				== ExecutiveGoalSheetRole.DIRECTOR);
		assertTrue(ExecutiveGoalSheetRole.fromRoleName("ROLE_CHIEF_EXECUTIVE_OFFICER").orElseThrow()
				== ExecutiveGoalSheetRole.CEO);
		assertTrue(ExecutiveGoalSheetRole.fromRoleName("ROLE_CEO").orElseThrow()
				== ExecutiveGoalSheetRole.CEO);
		assertTrue(ExecutiveGoalSheetRole.fromRoleName("ROLE_CHIEF_HR").orElseThrow()
				== ExecutiveGoalSheetRole.CHIEF);
		assertFalse(ExecutiveGoalSheetRole.fromRoleName("ROLE_ADMIN").isPresent());
	}
}