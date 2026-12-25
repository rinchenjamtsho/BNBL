package com.pms.system.dashboard;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.menu.entity.Menu;
import com.pms.system.menu.repository.MenuRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.RoleMenuMap;
import com.pms.system.user.repository.RoleMenuMapRepository;
import com.pms.system.user.repository.RoleRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class DashboardMenuInitializer implements CommandLineRunner {

	private static final String DASHBOARD_URL = "/dashboard/content";

	private final MenuRepository menuRepository;
	private final RoleRepository roleRepository;
	private final RoleMenuMapRepository roleMenuMapRepository;

	@Override
	@Transactional
	public void run(String... args) {
		Menu dashboardMenu = menuRepository.findAllByMenuUrl(DASHBOARD_URL).stream()
				.min(java.util.Comparator.comparing(Menu::getId))
				.orElse(null);
		if (dashboardMenu == null) {
			dashboardMenu = new Menu();
			dashboardMenu.setId(menuRepository.findAll().stream()
					.map(Menu::getId)
					.filter(Objects::nonNull)
					.max(Long::compareTo)
					.orElse(0L) + 1);
			dashboardMenu.setMenuName("Dashboard");
			dashboardMenu.setDisplayName("Dashboard");
			dashboardMenu.setMenuUrl(DASHBOARD_URL);
			dashboardMenu.setDisplayOrder(0);
			dashboardMenu.setActive(true);
			dashboardMenu = menuRepository.save(dashboardMenu);
		}

		for (Role role : roleRepository.findAll()) {
			List<RoleMenuMap> existingMappings = roleMenuMapRepository.findByRole(role);
			Set<Long> assignedMenuIds = existingMappings.stream()
					.map(mapping -> mapping.getMenu().getId())
					.collect(Collectors.toSet());
			if (!assignedMenuIds.contains(dashboardMenu.getId())) {
				RoleMenuMap mapping = new RoleMenuMap();
				mapping.setRole(role);
				mapping.setMenu(dashboardMenu);
				roleMenuMapRepository.save(mapping);
			}
		}
	}
}
