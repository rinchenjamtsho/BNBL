package com.pms.system.menu.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.pms.system.menu.entity.Menu;
import com.pms.system.menu.repository.MenuRepository;
import com.pms.system.user.repository.RoleMenuMapRepository;
import com.pms.system.user.repository.UserRepository;

class MenuServiceImplTest {

	@Test
	void menuSaveDefaultsMissingDisplayNameToMenuName() {
		MenuRepository menuRepository = mock(MenuRepository.class);
		MenuServiceImpl service = new MenuServiceImpl(menuRepository, mock(UserRepository.class),
				mock(RoleMenuMapRepository.class));
		when(menuRepository.saveAndFlush(any(Menu.class))).thenAnswer(invocation -> invocation.getArgument(0));
		Menu menu = new Menu();
		menu.setMenuName("  Feedback  ");

		var result = service.saveMenus(menu);

		assertEquals(true, result.isSuccess());
		assertEquals("Feedback", menu.getMenuName());
		assertEquals("Feedback", menu.getDisplayName());
		verify(menuRepository).saveAndFlush(menu);
	}

	@Test
	void menuSaveReturnsValidationMessageWhenMenuNameIsMissing() {
		MenuServiceImpl service = new MenuServiceImpl(mock(MenuRepository.class), mock(UserRepository.class),
				mock(RoleMenuMapRepository.class));
		Menu menu = new Menu();

		var result = service.saveMenus(menu);

		assertFalse(result.isSuccess());
		assertEquals("Enter a menu name.", result.getMessage());
	}
}
