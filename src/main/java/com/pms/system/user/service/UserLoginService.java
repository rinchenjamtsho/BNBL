package com.pms.system.user.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j //this is for the logger
public class UserLoginService implements UserDetailsService {

	//call the repo and service
	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	@Override
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {

		log.info("@@@LOGIN ATTEMPT: {}", username);
		
		//get the user by user name
		User user = userRepository.findByUsername(username).orElseThrow(() -> {
			log.warn("@@@USER ACCOUNT NOT FOUND: {}", username);
			return new UsernameNotFoundException("User not found: " + username);
		});

		log.info("@@@FOUND IN USER TABLE");

		//get the user roles assign to user
		List<GrantedAuthority> authorities = user.getUserRoles().stream()
				.map(userRole -> (GrantedAuthority) new SimpleGrantedAuthority(userRole.getRole().getRoleName())).toList();

		return new CustomUserDetails(user.getId(), user.getUsername(), user.getPassword(), authorities);
	}

}
