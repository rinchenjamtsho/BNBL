package com.pms.system.user.service;

import java.time.LocalDateTime;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;


@Service
@Transactional
public class LoginAttemptService {

	// this is used for the logging the error
	private static final Logger logger = LoggerFactory.getLogger(LoginAttemptService.class);

	private static final int MAX_FAILED_ATTEMPTS = 5;
	private static final long LOCK_MINUTES = 15;

	private final UserRepository userRepository;

	public LoginAttemptService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	@Transactional
	public boolean loginFailed(String username) {

		Optional<User> optionalUser = userRepository.findByUsername(username);

		if (optionalUser.isEmpty()) {
			return false;
		}

		User user = optionalUser.get();

		int attempts = user.getFailedLoginAttempts() == null ? 0 : user.getFailedLoginAttempts();

		attempts++;

		user.setFailedLoginAttempts(attempts);
		user.setLastFailedLogin(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));

		boolean locked = false;

		if (attempts >= 5) {

			user.setLoginLockedUntil(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE).plusMinutes(15));

			locked = true;

			logger.warn("User {} temporarily blocked after {} failed attempts", username, attempts);
		}

		userRepository.save(user);

		return locked;
	}

	public void loginSucceeded(String username) {

		userRepository.findByUsername(username).ifPresent(user -> {

			user.setFailedLoginAttempts(0);
			user.setLoginLockedUntil(null);
			user.setLastFailedLogin(null);

			userRepository.save(user);
		});
	}

	public boolean isBlocked(String username) {

		return userRepository.findByUsername(username).map(user -> {

			LocalDateTime lockedUntil = user.getLoginLockedUntil();

			if (lockedUntil == null) {
				return false;
			}

			// Lock expired
			if (LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE).isAfter(lockedUntil)) {

				user.setFailedLoginAttempts(0);
				user.setLoginLockedUntil(null);

				userRepository.save(user);

				return false;
			}

			return true;

		}).orElse(false);
	}

	public LocalDateTime getLockedUntil(String username) {

		return userRepository.findByUsername(username).map(User::getLoginLockedUntil).orElse(null);
	}
}
