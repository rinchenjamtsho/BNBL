package com.pms.system.component;

import java.security.Principal;
import java.util.Collections;
import java.util.List;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.pms.system.menu.dto.MenuDTO;
import com.pms.system.menu.service.MenuService;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

@ControllerAdvice
public class GlobalControllerAdvice {

	private final MenuService menuService;
	private final UserRepository userRepository;

	public GlobalControllerAdvice(MenuService menuService, UserRepository userRepository) {

		this.menuService = menuService;
		this.userRepository = userRepository;
	}

	@ModelAttribute("menus")
	public List<MenuDTO> populateMenus(Principal principal) {

		if (principal == null) {
			return Collections.emptyList();
		}

		User user = userRepository.findByUsername(principal.getName()).orElse(null);

		if (user == null) {
			return Collections.emptyList();
		}

		return menuService.getMenusByUserId(user.getId());
	}
}