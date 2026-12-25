package com.pms.system.user.service;

import java.util.List;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.user.dto.AdminActionDTO;
import com.pms.system.user.dto.UserFormBean;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.entity.UserRoles;
import com.pms.system.user.mapper.UserFrmBeanMapper;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.util.DateUtil;
import com.pms.system.util.GetCurrentUserUtil;

@Service
@Transactional
public class UserService implements UserDetailsService {

	private static final Logger logger = LoggerFactory.getLogger(UserService.class);

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final UserFrmBeanMapper userFrmBeanMapper;
	private final LoginAttemptService loginAttemptService;

	public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
			UserFrmBeanMapper userFrmBeanMapper, LoginAttemptService loginAttemptService) {

		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.userFrmBeanMapper = userFrmBeanMapper;
		this.loginAttemptService = loginAttemptService;
	}

	// =========================================================
	// SPRING SECURITY - LOAD USER
	// =========================================================

	@Override
	@Transactional(readOnly = true)
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {

		logger.info("@@@LOGIN ATTEMPT: {}", username);

		User user = userRepository.findByUsername(username).orElseThrow(() -> {

			logger.warn("@@@USER ACCOUNT NOT FOUND: {}", username);

			return new UsernameNotFoundException("User not found: " + username);
		});


		logger.info("@@@FOUND IN USER TABLE: {}", user.getUsername());

		// -----------------------------------------------------
		// GET USER AUTHORITIES
		// -----------------------------------------------------

		List<GrantedAuthority> authorities = getAuthorities(user);

		logger.info("@@@USER AUTHORITIES: {}", authorities);

		// -----------------------------------------------------
		// IMPORTANT:
		// user.getPassword() must be the BCrypt password
		// stored in the database.
		//
		// DO NOT encode the password again here.
		// -----------------------------------------------------
		
		return new CustomUserDetails(user.getId(), user.getUsername(), user.getPassword(), authorities);
	}

	// =========================================================
	// GET AUTHORITIES
	// =========================================================

	private List<GrantedAuthority> getAuthorities(User user) {

		List<GrantedAuthority> authorities = user.getUserRoles().stream()
				.map(userRole -> userRole.getRole().getRoleName())
				.filter(roleName -> roleName != null && !roleName.isBlank())
				.map(roleName -> {
					String normalized = roleName.trim().toUpperCase(Locale.ROOT);
					return (GrantedAuthority) new SimpleGrantedAuthority(
							normalized.startsWith("ROLE_") ? normalized : "ROLE_" + normalized);
				}).toList();

		boolean isApprover = authorities.stream().anyMatch(authority -> "ROLE_APPROVER".equals(authority.getAuthority()));
		boolean isAdmin = authorities.stream().anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
		if (isApprover && !isAdmin) {
			authorities = new ArrayList<>(authorities);
			authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
		}
		return authorities;
	}

	// =========================================================
	// LOAD USER BY ID
	// =========================================================

	@Transactional(readOnly = true)
	public CustomUserDetails loadUserById(Long userId) {

		logger.info("@@@Loading user by ID: {}", userId);

		User user = userRepository.findById(userId)
				.orElseThrow(() -> new UsernameNotFoundException("User not found with ID: " + userId));

		List<GrantedAuthority> authorities = getAuthorities(user);

		return new CustomUserDetails(user.getId(), user.getUsername(), user.getPassword(), authorities);
	}

	// =========================================================
	// REGISTER NEW USER
	// =========================================================

	@Transactional
	public Optional<UserFormBean> registerNewUser(UserFormBean dto) {

		logger.info("@@@Calling user registration method");

		// -----------------------------------------------------
		// CHECK DUPLICATE USERNAME
		// -----------------------------------------------------

		if (userRepository.findByUsername(dto.getUsername()).isPresent()) {

			logger.warn("@@@Username already exists: {}", dto.getUsername());

			return Optional.empty();
		}

		// -----------------------------------------------------
		// MAP DTO -> ENTITY
		// -----------------------------------------------------

		User user = userFrmBeanMapper.toEntity(dto);

		// -----------------------------------------------------
		// ENCODE PASSWORD ONCE
		// -----------------------------------------------------

		String encodedPassword = passwordEncoder.encode(dto.getPassword());

		user.setPassword(encodedPassword);

		user.setStatus(dto.getStatus());

		user.setCreatedat(DateUtil.getCurrentDateTime());

		// -----------------------------------------------------
		// SAVE
		// -----------------------------------------------------

		User savedUser = userRepository.save(user);

		logger.info("@@@USER CREATED SUCCESSFULLY - ID: {}", savedUser.getId());

		// -----------------------------------------------------
		// ENTITY -> DTO
		// -----------------------------------------------------

		UserFormBean savedDto = userFrmBeanMapper.toFrmBean(savedUser);

		/*
		 * Do not return encoded password to the UI.
		 */
		savedDto.setPassword(null);

		return Optional.of(savedDto);
	}

	// =========================================================
	// LIST USERS
	// =========================================================

	@Transactional(readOnly = true)
	public List<UserFormBean> listUsers() {

		logger.info("@@@Calling list users");

		return userRepository.findAll().stream()
				.map(user -> {
					UserFormBean dto = userFrmBeanMapper.toFrmBean(user);
					dto.setPassword(null);
					dto.setConfirmpwd(null);
					return dto;
				})
				.toList();
	}

	// =========================================================
	// FIND USER BY USERNAME
	// =========================================================

	@Transactional(readOnly = true)
	public Optional<User> findByUsername(String username) {

		logger.info("@@@Finding user by username: {}", username);

		return userRepository.findByUsername(username);
	}

	// =========================================================
	// GET ROLES BY USERNAME
	// =========================================================

	@Transactional(readOnly = true)
	public Set<Role> getRolesByUsername(String username) {

		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

		return user.getUserRoles().stream().map(UserRoles::getRole).collect(Collectors.toSet());
	}

	// =========================================================
	// GET USER BY ID
	// =========================================================

	@Transactional(readOnly = true)
	public UserFormBean getUserById(Long id) {

		logger.info("@@@Calling getUserById: {}", id);

		User user = userRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("User not found with id: " + id));

		UserFormBean dto = userFrmBeanMapper.toFrmBean(user);

		/*
		 * Never send the stored BCrypt password back to the HTML form.
		 */
		dto.setPassword(null);

		return dto;
	}

	// =========================================================
	// ADMIN ACTION
	// =========================================================

	@Transactional
	public boolean updateAdminActionStatus(AdminActionDTO dto) {

		logger.info("@@@Calling updateAdminActionStatus");

		try {

			String currentUser = GetCurrentUserUtil.getCurrentUsername();

			User user = userRepository.findById(dto.getApplicationId())
					.orElseThrow(() -> new RuntimeException("User not found"));

			user.setStatus(dto.getAdminActionStatus());

			user.setApproval_remarks(dto.getAdminRemarks());

			user.setApproved_at(DateUtil.getCurrentDateTime());

			user.setApproved_by(currentUser);

			userRepository.save(user);

			logger.info("@@@USER STATUS UPDATED: {}", user.getUsername());

			return true;

		} catch (Exception e) {

			logger.error("Error updating admin action status", e);

			return false;
		}
	}

	@Transactional
	public void resetPassword(String username, String newPassword) {

		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

		String encodedPassword = passwordEncoder.encode(newPassword);

		user.setPassword(encodedPassword);

		userRepository.save(user);

		logger.info("@@@PASSWORD RESET SUCCESSFUL FOR USER: {}", username);
	}
}