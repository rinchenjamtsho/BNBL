package com.pms.system.user.controller;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.user.dto.RoleFrmBean;
import com.pms.system.user.entity.Role;
import com.pms.system.user.mapper.RolesBeanMapper;
import com.pms.system.user.service.RoleServices;
import com.pms.system.user.service.UserService;
import com.pms.system.util.DateUtil;
import com.pms.system.wrapper.ServiceResponse;

@Controller
@RequestMapping("/role")
public class RoleMasterController {

	// this is used for the logging the error
	private static final Logger logger = LoggerFactory.getLogger(RoleMasterController.class);

	private static final String DISPLAY_ROLE_MANAGEMENT_FRM = "user/role-form";
	private static final String DISPLY_LIST_ROLES = "user/role-list";

//	call the repository

	private final RoleServices roleServices;
	private final RolesBeanMapper rolesBeanMapper;

	public RoleMasterController(RoleServices roleServices, RolesBeanMapper rolesBeanMapper) {
		this.roleServices = roleServices;
		this.rolesBeanMapper = rolesBeanMapper;
	}

	// Role management
	@GetMapping("/addrolefrm")
	public String addRole(Model model) {

		// add addtribute to form
		model.addAttribute("role", new RoleFrmBean());

		return DISPLAY_ROLE_MANAGEMENT_FRM;

	}

	// post role
	@PostMapping("/addrole")
	public String addRole(@ModelAttribute("role") RoleFrmBean roleFrmBean, RedirectAttributes redirectAttributes) {

		logger.info("@@@Calling th role save procedure---------------");

		// invoke ServiceResponse
		Role role = new Role();
		role = rolesBeanMapper.toEntity(roleFrmBean);

		role.setRoleId(Long.parseLong(DateUtil.getUniqueID()));

		ServiceResponse<Role> getResponse = roleServices.saveRole(role);

		// check the returntype
		if (getResponse.isSuccess()) {
			redirectAttributes.addFlashAttribute("successMessage", getResponse.getMessage());
		} else {
			redirectAttributes.addFlashAttribute("errorMessage", getResponse.getMessage());
		}

		return "redirect:/role/addrolefrm";
	}

//	List the roles
	@GetMapping("/lstroles")
	public String getRoles(Model model) {

		logger.info("@@@Calling the list Users Rols pro------------");

		List<RoleFrmBean> listRoles = roleServices.getRoles();
		model.addAttribute("lstRoles", listRoles);

		return DISPLY_LIST_ROLES;

	}

}
