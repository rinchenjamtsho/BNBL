package com.pms.system.user.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.user.dto.RoleFrmBean;
import com.pms.system.user.entity.Role;
import com.pms.system.user.mapper.RolesBeanMapper;
import com.pms.system.user.repository.RoleRepository;
import com.pms.system.wrapper.ServiceResponse;


@Service
public class RoleServices {

	// this is used for the logging the error
	private static final Logger logger = LoggerFactory.getLogger(RoleServices.class);

	private final RoleRepository roleRepository;
	private final RolesBeanMapper _rolesBeanMapper;

	// constructor
	public RoleServices(RoleRepository roleRepository, RolesBeanMapper rolesBeanMapper) {
		this.roleRepository = roleRepository;
		this._rolesBeanMapper=rolesBeanMapper;
	}

	// save role
	@Transactional
	public Role addRole(Role role) {

		logger.info("@@@Calling the save procedure..............");

		return roleRepository.saveAndFlush(role);
	}

	// using the save wrapper class
	@Transactional
	public ServiceResponse<Role> saveRole(Role role) {

		logger.info("@@@Calling the role service save proc----------------");

		try {
			// set the value to ID

			Role saveRole = roleRepository.saveAndFlush(role);

			return new ServiceResponse<Role>(true, "New Role Saved", saveRole);

		} catch (Exception e) {
			// TODO: handle exception
			return new ServiceResponse<Role>(false, "Failed to save information", null);
		}
	}

	@Transactional(readOnly = true)
	public List<Role> getRoles_OLD() {

		logger.info("@@@Calling the get roles procedure..................");

		return roleRepository.findAll();
	}

	@Transactional(readOnly = true)
	public List<RoleFrmBean> getRoles() {

		logger.info("@@@Calling the get roles procedure..................");

		List<Role> roles = roleRepository.findAll();
		
		return _rolesBeanMapper.toFrmBean(roles);
	}

	// get role by Id
	@Transactional
	public Role getRoleById(Long roleId) {
		return roleRepository.findById(roleId)
				.orElseThrow(() -> new RuntimeException("Role not found with ID: " + roleId));
	}
}
