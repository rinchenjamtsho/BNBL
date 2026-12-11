package com.pms.system.menu.controller;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.menu.dto.MenuDTO;
import com.pms.system.menu.dto.MenuFrmBean;
import com.pms.system.menu.dto.RoleMenuMapFrmBean;
import com.pms.system.menu.entity.Menu;
import com.pms.system.menu.repository.MenuRepository;
import com.pms.system.menu.service.MenuService;
import com.pms.system.user.dto.RoleFrmBean;
import com.pms.system.user.entity.Role;
import com.pms.system.user.mapper.MenuFrmBeanMapper;
import com.pms.system.user.service.RoleMenuMapServices;
import com.pms.system.user.service.RoleMenuService;
import com.pms.system.user.service.RoleServices;
import com.pms.system.wrapper.ServiceResponse;

@Controller
@RequestMapping("/menus")
public class MenuController {

	// this is used for the logging the error
	private static final Logger logger = LoggerFactory.getLogger(MenuController.class);

	// setting the static variable for the form call
	private static String DISPLAY_MENU_ENRTY_FRM = "menu/MenuFrm";
	private static String DISPLAY_ROLE_MENU_MAPPING_FRM = "menu/RoleMenuMappFrm";

	// call the service repo
	private final MenuService _menuServices;
	private final MenuFrmBeanMapper _menuFrmBeanMapper;
	private final RoleServices _roleServices;
	private final MenuRepository _menuRepository;
	private final RoleMenuService _roleMenuService;
	private final RoleMenuMapServices _roleMenuMapServices;

	// constructors
	public MenuController(MenuService menuServices, MenuFrmBeanMapper menuFrmBeanMapper,
			RoleServices roleServices, MenuRepository menuRepository,
			RoleMenuService roleMenuService, RoleMenuMapServices roleMenuMapServices) {
		this._menuServices = menuServices;
		this._menuFrmBeanMapper = menuFrmBeanMapper;
		this._roleServices = roleServices;
		this._menuRepository = menuRepository;
		this._roleMenuService = roleMenuService;
		this._roleMenuMapServices = roleMenuMapServices;
	}

	// Fget menu entry frm
	@GetMapping("/menu-form")
	public String getMenuEntryFrm(Model model) {

		logger.info("@@@Caliing the menu entry forms.................");

		model.addAttribute("menu", new MenuFrmBean());

		List<Menu> getMenus = _menuServices.getAllMenus();
		model.addAttribute("menus", getMenus);

		return DISPLAY_MENU_ENRTY_FRM;
	}

	// add new menu
	@PostMapping("/add")
	public String addMenu(@ModelAttribute("menu") MenuFrmBean menuFrmBean, RedirectAttributes redirectAttributes) {

		logger.info("@@@Calling the menu save proc.......................");

		// get the frmbean and pass to entity
		Menu menu = new Menu();
		menu = _menuFrmBeanMapper.toEntity(menuFrmBean);

		menu.setMenuName(menuFrmBean.getMenuName());
		menu.setDisplayName(menuFrmBean.getDisplayName());

		if (menuFrmBean.getParentId() != null) {
			Menu parentMenu = _menuServices.getMenuById(menuFrmBean.getParentId());
			menu.setParent(parentMenu);
		} else {
			menu.setParent(null);
		}

		ServiceResponse<Menu> getResponse = _menuServices.saveMenus(menu);

		// check the returntype
		if (getResponse.isSuccess()) {
			redirectAttributes.addFlashAttribute("successMessage", getResponse.getMessage());
		} else {
			redirectAttributes.addFlashAttribute("errorMessage", getResponse.getMessage());
		}

		return "redirect:/menus/menu-form";
	}

	// get menu list
	@GetMapping("/lstmenus")
	public String getMenulst(Model model) {

		logger.info("@@@Calling Role lst proc......................");

		return null;
	}

	// ROLE MENU SECTION

	// Load page
	@GetMapping("/rolemenumap-form")
	public String loadRoleMenuPage(Model model) {

		logger.info("@@@Calling the loadRoleMenuPage proc.......................... ");

		List<Menu> lstMenus = _menuRepository.findAll();
		model.addAttribute("menus", lstMenus);

		List<RoleFrmBean> lstAllRoles = _roleServices.getRoles();
		model.addAttribute("roles", lstAllRoles);

		// form bean
		model.addAttribute("rolemenufrmbean", new RoleMenuMapFrmBean());

		return DISPLAY_ROLE_MENU_MAPPING_FRM;
	}


	// Load menus for selected role (AJAX GET)
	@GetMapping("/menus")
	@ResponseBody
	public Map<String, Object> getMenusForRole(@RequestParam Long roleId) {

		Role role = _roleServices.getRoleById(roleId);
		List<Menu> allMenus = _menuRepository.findAll();
		Set<Menu> assignedMenus = _roleMenuMapServices.getMenusByRole(roleId);

		Map<String, Object> response = new HashMap<>();
		response.put("menus", buildMenuTree(allMenus));
		response.put("assignedMenuIds", assignedMenus.stream().map(Menu::getId).toList());
		response.put("roleName", role.getRoleName());

		return response;
	}

	// Save menu assignments (AJAX POST)
	@PostMapping("/save")
	@ResponseBody
	public Map<String, Object> saveRoleMenu(@RequestParam Long roleId, @RequestBody List<Long> menuIds) {
		
		logger.info("@@@Calling this saveRoleMenu proc............");
		
		_roleMenuService.updateRoleMenus(roleId, menuIds);
		Map<String, Object> response = new HashMap<>();
		response.put("status", "success");

		return response;
	}


	// loading the menu dinamically by the ajax call
	public static List<MenuDTO> buildMenuTree(List<Menu> menus) {

		logger.info("@@@Calling the menu load by Ajax..................");

		Map<Long, MenuDTO> map = new HashMap<>();
		List<MenuDTO> roots = new ArrayList<>();

		// Step 1: Convert all menus to DTO
		for (Menu m : menus) {
			map.put(m.getId(),
					new MenuDTO(m.getId(), m.getMenuName(), m.getMenuUrl(), m.getIcon(), m.getDisplayOrder()));
		}

		// Step 2: Link children to parents
		for (Menu m : menus) {
			MenuDTO dto = map.get(m.getId());
			if (m.getParent() != null && map.containsKey(m.getParent().getId())) {
				map.get(m.getParent().getId()).getChildren().add(dto);
			} else {
				roots.add(dto); // top-level menu
			}
		}

		// Optional: sort children by displayOrder
		sortMenuTree(roots);

		return roots;
	}

	private static void sortMenuTree(List<MenuDTO> menuList) {
		menuList.sort(Comparator.comparingInt(m -> m.getDisplayOrder() != null ? m.getDisplayOrder() : 0));
		for (MenuDTO m : menuList) {
			sortMenuTree(m.getChildren());
		}
	}

}
