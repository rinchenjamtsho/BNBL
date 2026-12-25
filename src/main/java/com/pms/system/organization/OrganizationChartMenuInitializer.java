package com.pms.system.organization;

import java.util.List;
import java.util.Locale;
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
public class OrganizationChartMenuInitializer implements CommandLineRunner {

	private static final String ORGANIZATION_CHART_URL = "/organization-chart";
	private static final Set<String> EDITOR_ROLES = Set.of("ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR");

	private final MenuRepository menuRepository;
	private final RoleRepository roleRepository;
	private final RoleMenuMapRepository roleMenuMapRepository;

	@Override
	@Transactional
	public void run(String... args) {
		Menu masterMenu = findMasterMenu();
		Menu chartMenu = menuRepository.findAllByMenuUrl(ORGANIZATION_CHART_URL).stream()
				.filter(menu -> "Organization Chart".equalsIgnoreCase(menu.getMenuName()))
				.findFirst()
				.orElseGet(() -> menuRepository.findAllByMenuUrl(ORGANIZATION_CHART_URL).stream()
						.min(java.util.Comparator.comparing(Menu::getId))
						.orElse(null));
		if (chartMenu == null) {
			chartMenu = menuRepository.findFirstByMenuNameIgnoreCase("Organization Chart").orElse(null);
		}
		if (chartMenu == null) {
			chartMenu = new Menu();
			chartMenu.setId(nextMenuId());
			chartMenu.setMenuName("Organization Chart");
			chartMenu.setDisplayName("Organization Chart");
			chartMenu.setMenuUrl(ORGANIZATION_CHART_URL);
			chartMenu.setDisplayOrder(50);
		}
		chartMenu.setParent(masterMenu);
		chartMenu.setActive(true);
		chartMenu = menuRepository.save(chartMenu);

		for (Role role : roleRepository.findAll()) {
			if (!EDITOR_ROLES.contains(normalizeRole(role.getRoleName()))) {
				continue;
			}
			List<RoleMenuMap> existingMappings = roleMenuMapRepository.findByRole(role);
			Set<Long> assignedMenuIds = existingMappings.stream()
					.map(mapping -> mapping.getMenu().getId())
					.collect(Collectors.toSet());
			if (!assignedMenuIds.contains(chartMenu.getId())) {
				RoleMenuMap mapping = new RoleMenuMap();
				mapping.setRole(role);
				mapping.setMenu(chartMenu);
				roleMenuMapRepository.save(mapping);
			}
		}
	}

	private Menu findMasterMenu() {
		return menuRepository.findAll().stream()
				.filter(menu -> {
					String name = normalize(menu.getMenuName());
					return name.equals("master") || name.equals("masters");
				})
				.findFirst()
				.orElseGet(this::createMasterMenu);
	}

	private Menu createMasterMenu() {
		Menu menu = new Menu();
		menu.setId(nextMenuId());
		menu.setMenuName("Master");
		menu.setDisplayName("Master");
		menu.setDisplayOrder(40);
		menu.setActive(true);
		return menuRepository.save(menu);
	}

	private Long nextMenuId() {
		return menuRepository.findAll().stream()
				.map(Menu::getId)
				.filter(id -> id != null)
				.max(Long::compareTo)
				.orElse(0L) + 1;
	}

	private String normalizeRole(String roleName) {
		String normalized = roleName == null ? "" : roleName.trim().toUpperCase(Locale.ROOT);
		return normalized.startsWith("ROLE_") ? normalized.substring(5) : normalized;
	}

	private String normalize(String value) {
		return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
	}
}
