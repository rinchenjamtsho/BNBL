package com.pms.system.user.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.user.dto.AdminActionDTO;
import com.pms.system.user.dto.RoleFrmBean;
import com.pms.system.user.dto.UserFormBean;
import com.pms.system.user.dto.UserRolesFrmBean;
import com.pms.system.user.entity.User;
import com.pms.system.user.mapper.RolesBeanMapper;
import com.pms.system.user.mapper.UserFrmBeanMapper;
import com.pms.system.user.service.RoleServices;
import com.pms.system.user.service.UserRolesServices;
import com.pms.system.user.service.UserService;

@Controller
@RequestMapping("/user")
public class UserRegistrationController {

	// this is used for the logging the error
	private static final Logger logger = LoggerFactory.getLogger(UserRegistrationController.class);

	// setting the static variable for the form call
	private static String DISPLAY_ADMIN_USER_REGISTRATION_FRM = "user/registration-form";
	private static String DISPLAY_USERS_LST = "user/userlist-form";
	private static String DISPLAY_USER_ROLE_MAPPING_FRM = "menu/UserRoleMappingFrm";

	private static String DISPLAY_USER_PREVILAGE_FRM = "user/usermanagement-form";

//		calling the repository
	private final UserService _userService;
	private final UserRolesServices _userRolesServices;
	private final RoleServices _roleServices;
	private final UserFrmBeanMapper _userFrmBeanMapper;
	private final RolesBeanMapper _rolesBeanMapper;

	public UserRegistrationController(UserService userService, UserRolesServices userRolesServices,
			RoleServices roleServices, UserFrmBeanMapper userFrmBeanMapper, RolesBeanMapper rolesBeanMapper) {
		this._userService = userService;
		this._userRolesServices = userRolesServices;
		this._roleServices = roleServices;
		this._userFrmBeanMapper = userFrmBeanMapper;
		this._rolesBeanMapper = rolesBeanMapper;
	}

	// This is for the Administrator User Registration form
	@GetMapping("/registration-form")
	public String getUserRegistrationForm(Model model) {

		logger.info("@@@Calling the User Registration Form--------");

		model.addAttribute("user", new UserFormBean());

		return DISPLAY_ADMIN_USER_REGISTRATION_FRM;
	}

	@PostMapping("/save")
	public String addUser(@ModelAttribute("user") UserFormBean dto, RedirectAttributes redirectAttributes) {

		logger.info("@@@Calling the new User save method---------------------");

		// checking the password and passwordconfirmation
		if (!dto.getPassword().equals(dto.getConfirmpwd())) {
			redirectAttributes.addFlashAttribute("warningMessage", "Password does not match, try again");
			return "redirect:/user/registration-form";
		}

		try {

			Optional<UserFormBean> savedUser = _userService.registerNewUser(dto);

			if (savedUser.isPresent()) {

				redirectAttributes.addFlashAttribute("successMessage", "User registered successfully.");

			} else {

				redirectAttributes.addFlashAttribute("warningMessage", "Userid/username already exists.");
			}

		} catch (Exception e) {

			redirectAttributes.addFlashAttribute("errorMessage", "Unable to register user.");
		}

		return "redirect:/user/registration-form";
	}

//		list the users
	@GetMapping("/listusers")
	public String listUsers(Model model) {

		logger.info("@@@Calling the user list procedure..............");

		List<User> users = _userService.listUsers();
		model.addAttribute("users", users);
		model.addAttribute("totalUsers", users.size());
		model.addAttribute("activeUsers",
				users.stream().filter(user -> ApplicationStatus.ACTIVE.equals(user.getStatus())).count());
		model.addAttribute("inactiveUsers",
				users.stream().filter(user -> ApplicationStatus.INACTIVE.equals(user.getStatus())).count());

		return DISPLAY_USERS_LST;
	}

//		for the testing
	@RequestMapping("/others")
	public String getOtherPage() {
		return "OtherFrm";
	}

	// User Roles Mapping
	// created on date 22/03/2026
	// Author : TTobgay
	// Home
	// Display the role assigned to the selected user
	@GetMapping({ "/userrolemap-form", "/userrolemapfrm" })
	public String getUserRoleMappingFrm(Model model, Authentication authentication) {
		requireHrAdministrator(authentication);

		logger.info("@@@Calling the User and Role mapping Pro-------------");

//		setting for the form load
		UserRolesFrmBean userRolesFrmBean = new UserRolesFrmBean();
		model.addAttribute("userrolemap", userRolesFrmBean);

//		listing the Roles and map to formBean with mappers
		List<RoleFrmBean> roletofrmbean = _roleServices.getRoles();
		model.addAttribute("roles", roletofrmbean);

//		list the users and map to from bean with mapper
		List<User> lstUser = _userService.listUsers();
		List<UserFormBean> usertofrmbean = _userFrmBeanMapper.toFrmBean(lstUser);

		model.addAttribute("users", usertofrmbean);

		return DISPLAY_USER_ROLE_MAPPING_FRM;
	}

	// new code
	@PostMapping("/userrolemap")
	public String assignMultipleRoles(@RequestParam(value = "id", required = false) Long userId,
			@RequestParam(value = "roleIds", required = false) List<Long> roleIds,
			RedirectAttributes redirectAttributes, Authentication authentication) {
		requireHrAdministrator(authentication);

		if (userId == null) {
			redirectAttributes.addFlashAttribute("warningMessage",
					"Select a user before updating role assignments.");
			return "redirect:/user/userrolemapfrm";
		}

		try {

			if (roleIds == null) {
				roleIds = new ArrayList<>();
			}

			logger.info("User ID: {}", userId);
			logger.info("Selected Role IDs: {}", roleIds);

			_userRolesServices.assignRolesToUser(userId, roleIds);

			redirectAttributes.addFlashAttribute("successMessage",
					"Roles assigned successfully to user: " + userId);

		} catch (Exception e) {
			logger.error("Error assigning roles", e);

			redirectAttributes.addFlashAttribute("errorMessage",
					"Failed to assign roles. Please try again.");
		}

		return "redirect:/user/userrolemapfrm";
	}

	private void requireHrAdministrator(Authentication authentication) {
		boolean authorized = authentication != null && authentication.isAuthenticated()
				&& authentication.getAuthorities().stream()
						.map(authority -> authority.getAuthority().toUpperCase(java.util.Locale.ROOT))
						.anyMatch(role -> role.equals("ROLE_ADMIN") || role.equals("ROLE_APPROVER")
								|| role.equals("ROLE_HR_ADMIN") || role.equals("ROLE_HR_ADMINISTRATOR"));
		if (!authorized) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only an HR Administrator can assign user roles.");
		}
	}

	// USER PREVILAGES MANAGEMENT
	// CREATED ON DT 03/05/2026
	// PALCE : HOME
	@GetMapping("/edit/{id}")
	public String editUser(@PathVariable Long id, Model model) {

		UserFormBean userBeans = _userService.getUserById(id);

		model.addAttribute("user", userBeans);

		// Verifier statuses
		List<ApplicationStatus> status = List.of(ApplicationStatus.ACTIVE, ApplicationStatus.INACTIVE);

		model.addAttribute("statuses", status);

		// Verifier remarks/action
		AdminActionDTO dto = new AdminActionDTO();
		dto.setApplicationId(id);

		model.addAttribute("adminActionDto", dto);

		return DISPLAY_USER_PREVILAGE_FRM;
	}

	// SAVE THE USER ALTERED INFORMATION

	@PostMapping("/status-update")
	public String saveUserStatus(@ModelAttribute AdminActionDTO dto, RedirectAttributes redirectAttributes) {

		logger.info("@@@Calling the saveUserStatus proc ............");

		try {

			// check the application and save the approver remarks
			boolean success = _userService.updateAdminActionStatus(dto);

			if (success) {
				redirectAttributes.addFlashAttribute("successMessage", "User status updated successfully.");

			} else {
				redirectAttributes.addFlashAttribute("errorMessage", "Failed to update user status.");
			}

		} catch (Exception e) {

			logger.error("Error while loading applications", e);

			redirectAttributes.addFlashAttribute("errorMessage", "System error occurred. Please try again later.");
		}

		return "redirect:/user/listusers";
	}

}