package com.pms.system.menu.service;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.pms.system.menu.dto.MenuDTO;
import com.pms.system.menu.entity.Menu;
import com.pms.system.wrapper.ServiceResponse;

public interface MenuService {

	Menu saveMenu(Menu menu);

	ServiceResponse<Menu> saveMenus(Menu menu);

	List<Menu> getAllMenus();

	Menu getMenuById(Long id);

	void deleteMenu(Long id);

	// For dynamic role-based menu
	Set<Menu> getMenusByUser(Long userId);

	List<Menu> getMenusLstByUser(Long userId);

	List<MenuDTO> getMenusByUserId(Long userId);

	List<MenuDTO> buildMenuTree(List<MenuDTO> menus);

	List<Menu> getMenusForUser(Long userId);

	List<MenuDTO> getSidebarMenus(Long userId);
	
	List<MenuDTO> getSidebarMenus(Long userId, Long studentId);

	// menu display
	List<MenuDTO> getAllMenusTree();
	

	
}
