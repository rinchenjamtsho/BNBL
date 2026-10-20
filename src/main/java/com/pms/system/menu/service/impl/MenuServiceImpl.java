package com.pms.system.menu.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import com.pms.system.menu.dto.MenuDTO;
import com.pms.system.menu.entity.Menu;
import com.pms.system.menu.repository.MenuRepository;
import com.pms.system.menu.service.MenuService;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.entity.UserRoles;
import com.pms.system.user.repository.RoleMenuMapRepository;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.util.DateUtil;
import com.pms.system.wrapper.ServiceResponse;

import jakarta.transaction.Transactional;

@Service
public class MenuServiceImpl implements MenuService {

	// this is used for the logging the error
	private static final Logger logger = LoggerFactory.getLogger(MenuServiceImpl.class);

	private final MenuRepository _menuRepository;
	private final UserRepository _userRepository;
	private final RoleMenuMapRepository _roleMenuMapRepository;

	public MenuServiceImpl(MenuRepository menuRepository, UserRepository userRepository,
			RoleMenuMapRepository roleMenuMapRepository) {
		this._menuRepository = menuRepository;
		this._userRepository = userRepository;
		this._roleMenuMapRepository = roleMenuMapRepository;
	}

	@Override
	public Menu saveMenu(Menu menu) {
		prepareMenu(menu);
		return _menuRepository.save(menu);
	}

	@Override
	public List<Menu> getAllMenus() {
		return _menuRepository.findAll();
	}

	@Override
	public Menu getMenuById(Long id) {
		return _menuRepository.findById(id).orElseThrow(() -> new RuntimeException("Menu not found"));
	}

	@Override
	public void deleteMenu(Long id) {
		_menuRepository.deleteById(id);
	}

	// 🔥 Dynamic menu based on user roles
	@Override
	public Set<Menu> getMenusByUser(Long userId) {

		User user = _userRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));

		Set<Menu> menus = new HashSet<>();

		for (UserRoles ur : user.getUserRoles()) {
			Role role = ur.getRole();
			menus.addAll(role.getMenus());
		}

		return menus;
	}

	@Override
	public ServiceResponse<Menu> saveMenus(Menu menu) {
		logger.info("@@@Calling the menu service save proc----------------");
		try {
			prepareMenu(menu);
		} catch (IllegalArgumentException e) {
			return new ServiceResponse<Menu>(false, e.getMessage(), null);
		}

		try {
			// set the value to ID
			menu.setId(Long.parseLong(DateUtil.getUniqueID()));

			Long parentId = (menu.getParent() != null) ? menu.getParent().getId() : null;

			System.out.println("@@@Chaking the value of theis:" + parentId);

			// call the save proc
			Menu saveMenu = _menuRepository.saveAndFlush(menu);

			return new ServiceResponse<Menu>(true, "New Mneu Saved", saveMenu);

		} catch (DataAccessException e) {
			logger.error("Failed to save menu '{}'.", menu.getMenuName(), e);
			return new ServiceResponse<Menu>(false,
					"Could not save the menu. Confirm the menu name is unique and all required fields are valid.", null);
		}
	}

	private void prepareMenu(Menu menu) {
		if (menu == null || menu.getMenuName() == null || menu.getMenuName().isBlank()) {
			throw new IllegalArgumentException("Enter a menu name.");
		}
		menu.setMenuName(menu.getMenuName().trim());
		if (menu.getDisplayName() == null || menu.getDisplayName().isBlank()) {
			menu.setDisplayName(menu.getMenuName());
		} else {
			menu.setDisplayName(menu.getDisplayName().trim());
		}
	}

	// Get menus by user ID
	@Transactional
	public List<MenuDTO> getMenusByUserId(Long userId) {

		User user = _userRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));

		// Get all roles assigned to user
		Set<Role> roles = user.getUserRoles().stream().map(UserRoles::getRole).collect(Collectors.toSet());

		// Get all menus assigned to those roles
		Set<Menu> menuSet = new HashSet<>();

		for (Role role : roles) {
			menuSet.addAll(_roleMenuMapRepository.findMenusByRoleId(role.getRoleId()));
		}

		/*
		 * Convert Menu -> MenuDTO
		 */
		List<MenuDTO> menuList = menuSet.stream().map(menu -> {

			MenuDTO dto = new MenuDTO(menu.getId(), menu.getMenuName(), menu.getMenuUrl(), menu.getIcon(),
					menu.getDisplayOrder());

			// IMPORTANT
			if (menu.getParent() != null) {
				dto.setParentId(menu.getParent().getId());
			}

			return dto;
		}).sorted(Comparator.comparing(MenuDTO::getDisplayOrder, Comparator.nullsLast(Integer::compareTo)))
				.collect(Collectors.toList());

		return buildMenuTree(menuList);
	}

	// Recursive tree builder
	@Override
	public List<MenuDTO> buildMenuTree(List<MenuDTO> allMenus) {

		Map<Long, MenuDTO> menuMap = allMenus.stream().collect(Collectors.toMap(MenuDTO::getId, menu -> menu));

		List<MenuDTO> rootMenus = new ArrayList<>();

		for (MenuDTO menu : allMenus) {

			Long parentId = menu.getParentId();

			// Parent/root menu
			if (parentId == null) {

				rootMenus.add(menu);

			} else {

				// Find its parent
				MenuDTO parent = menuMap.get(parentId);

				if (parent != null) {

					parent.getChildren().add(menu);
				}
			}
		}

		// Sort everything recursively
		rootMenus.sort(menuComparator());

		rootMenus.forEach(this::sortChildrenRecursively);

		return rootMenus;
	}

	private void sortChildrenRecursively(MenuDTO menu) {

		if (menu.getChildren() == null || menu.getChildren().isEmpty()) {
			return;
		}

		menu.getChildren().sort(menuComparator());

		menu.getChildren().forEach(this::sortChildrenRecursively);
	}

	private Comparator<MenuDTO> menuComparator() {

		return Comparator.comparing(MenuDTO::getDisplayOrder, Comparator.nullsLast(Integer::compareTo));
	}

	@Override
	public List<Menu> getMenusLstByUser(Long userId) {
		return null;
	}

	@Cacheable(value = "userMenus", key = "#userId")
	public List<Menu> getMenusForUser(Long userId) {

		List<Menu> menus = _menuRepository.findMenusByUserId(userId);
		return menus;
	}

	// NEW CODE
	@Transactional
	public List<MenuDTO> getSidebarMenus(Long userId, Long studentId) {

		List<Menu> userMenus = _menuRepository.getSidebarMenus(userId);

		if (userMenus == null || userMenus.isEmpty()) {
			return Collections.emptyList();
		}

		Map<Long, Menu> menuMap = new HashMap<>();

		for (Menu menu : userMenus) {
			menuMap.put(menu.getId(), menu);
		}

		for (Menu menu : userMenus) {
			Menu parent = menu.getParent();

			while (parent != null) {
				menuMap.putIfAbsent(parent.getId(), parent);
				parent = parent.getParent();
			}
		}

		Map<Long, MenuDTO> dtoMap = new HashMap<>();

		for (Menu menu : menuMap.values()) {

			MenuDTO dto = new MenuDTO();
			dto.setId(menu.getId());
			dto.setMenuName(menu.getMenuName());
			dto.setMenuUrl(menu.getMenuUrl());
			dto.setIcon(menu.getIcon());
			dto.setDisplayOrder(menu.getDisplayOrder());
			dto.setChildren(new ArrayList<>());

			dtoMap.put(menu.getId(), dto);
		}

		List<MenuDTO> roots = new ArrayList<>();

		for (Menu menu : menuMap.values()) {

			MenuDTO dto = dtoMap.get(menu.getId());

			if (menu.getParent() != null) {

				MenuDTO parentDto = dtoMap.get(menu.getParent().getId());

				if (parentDto != null) {
					parentDto.getChildren().add(dto);
				} else {
					roots.add(dto);
				}

			} else {
				roots.add(dto);
			}
		}

		sortMenus(roots);

		return roots;
	}

	private void sortMenus(List<MenuDTO> menus) {
		if (menus == null || menus.isEmpty()) {
			return;
		}

		menus.sort(Comparator.comparing(MenuDTO::getDisplayOrder, Comparator.nullsLast(Integer::compareTo)));

		for (MenuDTO menu : menus) {
			sortMenus(menu.getChildren());
		}
	}

	// Helper method
	private Menu findMenuById(List<Menu> menus, Long id) {
		for (Menu m : menus) {
			if (m.getId().equals(id))
				return m;
		}
		return null;

	}

	// get menutree

	public List<MenuDTO> getAllMenusTree() {

		List<Menu> allMenus = _menuRepository.findAll();

		Map<Long, MenuDTO> dtoMap = new HashMap<>();

		// Step 1: Convert to DTO
		for (Menu m : allMenus) {
			System.out.println("@@@ getAllMenusTree value :" + m.getMenuName());
			dtoMap.put(m.getId(), new MenuDTO(m.getId(), m.getMenuName(), m.getMenuUrl()));
		}

		// Step 2: Build tree
		List<MenuDTO> roots = new ArrayList<>();

		for (Menu m : allMenus) {
			System.out.println("@@@ getAllMenusTree to menu value :" + m.getMenuName());
			MenuDTO dto = dtoMap.get(m.getId());

			if (m.getParent() != null) {
				System.out.println("   Parent ID: " + m.getParent().getId());
				MenuDTO parentDto = dtoMap.get(m.getParent().getId());
				if (parentDto != null) {
					parentDto.getChildren().add(dto);
				}
			} else {

				roots.add(dto);
			}
		}

		return roots;
	}

	@Override
	public List<MenuDTO> getSidebarMenus(Long userId) {
		return null;
	}


}
