package com.pms.system.user.service;

import java.time.LocalDateTime;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.email.service.EmailServices;
import com.pms.system.user.dto.PasswordResetTokenDTO;
import com.pms.system.user.entity.PasswordResetToken;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.PasswordResetTokenRepository;
import com.pms.system.user.repository.UserRepository;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;


@Service
@Getter
@Setter
@RequiredArgsConstructor
public class PasswordResetServices {

	// this is used for the logging the error
	private static final Logger logger = LoggerFactory.getLogger(PasswordResetServices.class);
	
	// call repo
	private final UserRepository _userRepository;
	private final PasswordEncoder _passwordEncoder;
	private final PasswordResetTokenRepository _passwordResetTokenRepository;
	private final EmailServices _emailServices;

	
	@Transactional
	public void saveNewPassword(PasswordResetTokenDTO request) {

		logger.info("@@@saveNewPassword is called.........");
		
		PasswordResetToken resetToken = _passwordResetTokenRepository.findByToken(request.getToken())
				.orElseThrow(() -> new RuntimeException("Invalid reset token"));

		if (resetToken.getExpiryDate().isBefore(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE))) {
			throw new RuntimeException("Reset token has expired");
		}

		User user = resetToken.getUser();

		user.setPassword(_passwordEncoder.encode(request.getNewPassword()));
		_userRepository.save(user);

		_passwordResetTokenRepository.delete(resetToken);
	}

	@Transactional
	public void processForgotPassword(String email) {

		logger.info("@@@processForgotPassword is called.........");
		
		User user = _userRepository.findByEmailAddress(email).orElseThrow(() -> new RuntimeException("User not found"));

		String token = UUID.randomUUID().toString();

		PasswordResetToken resetToken = new PasswordResetToken();
		resetToken.setToken(token);
		resetToken.setUser(user);
		resetToken.setExpiryDate(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE).plusHours(1));

		_passwordResetTokenRepository.save(resetToken);

		_emailServices.sendPasswordResetEmail(user.getEmailAddress(), token);
	}
}
