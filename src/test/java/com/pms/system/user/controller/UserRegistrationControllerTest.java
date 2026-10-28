package com.pms.system.user.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.user.dto.UserFormBean;
import com.pms.system.user.entity.User;
import com.pms.system.user.mapper.RolesBeanMapper;
import com.pms.system.user.mapper.UserFrmBeanMapper;
import com.pms.system.user.service.RoleServices;
import com.pms.system.user.service.UserRolesServices;
import com.pms.system.user.service.UserService;

class UserRegistrationControllerTest {

	@Test
	void listsUsersWithAccountStatusTotals() {
		UserService userService = mock(UserService.class);
		User activeUserOne = new User();
		activeUserOne.setStatus(ApplicationStatus.ACTIVE);
		User activeUserTwo = new User();
		activeUserTwo.setStatus(ApplicationStatus.ACTIVE);
		User inactiveUser = new User();
		inactiveUser.setStatus(ApplicationStatus.INACTIVE);
		User pendingUser = new User();
		pendingUser.setStatus(ApplicationStatus.PENDING);
		when(userService.listUsers()).thenReturn(List.of(activeUserOne, activeUserTwo, inactiveUser, pendingUser));

		UserRegistrationController controller = new UserRegistrationController(userService,
				mock(UserRolesServices.class), mock(RoleServices.class), mock(UserFrmBeanMapper.class),
				mock(RolesBeanMapper.class));
		ExtendedModelMap model = new ExtendedModelMap();

		String view = controller.listUsers(model);

		assertEquals("user/userlist-form", view);
		assertEquals(4, model.get("totalUsers"));
		assertEquals(2L, model.get("activeUsers"));
		assertEquals(1L, model.get("inactiveUsers"));
	}

	@Test
	void redirectsPasswordMismatchToRegistrationForm() {
		UserService userService = mock(UserService.class);
		UserRegistrationController controller = new UserRegistrationController(userService,
				mock(UserRolesServices.class), mock(RoleServices.class), mock(UserFrmBeanMapper.class),
				mock(RolesBeanMapper.class));
		UserFormBean user = new UserFormBean();
		user.setPassword("first");
		user.setConfirmpwd("different");
		RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

		String view = controller.addUser(user, redirectAttributes);

		assertEquals("redirect:/user/registration-form", view);
		assertEquals("Password does not match, try again", redirectAttributes.getFlashAttributes().get("message"));
		verifyNoInteractions(userService);
	}
}