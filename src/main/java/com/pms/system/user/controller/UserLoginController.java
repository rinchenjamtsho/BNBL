package com.pms.system.user.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.user.dto.PasswordResetTokenDTO;
import com.pms.system.user.service.PasswordResetServices;
import com.pms.system.user.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/user")
public class UserLoginController {

	// setting the static variable for the form call
	private static String DISPLAY_LOGIN_FORM = "login/login-form";
	private static String DISPLAY_USER_DASHBOARD_PAGE = "layouts/dashboard";
	private static String DISPLAY_PASSWORD_RESET_PAGE = "password/password-reset-form";
	private static String DISPLAY_PASSWORD_RESET_REQUEST_PAGE = "password/password-reset-request-form";
	private static String DISPLAY_PASSWORD_RESET_NOTICE_PAGE = "password/password-reset-notice-form";

	private final UserService _userService;
	private final PasswordResetServices _authService;
	
	
	// load user login form
	@GetMapping("/login")
	public String showUserLoginForm() {

		// logger
		log.info("Show user login form");

		return DISPLAY_LOGIN_FORM;
	}

	// calling the dashboard after validating the user credential
	@GetMapping("/dashboard")
	public String getDashboard(Model model, Principal principal, HttpServletRequest request) {

		log.info("@@@@Calling the getDashboard proc...................");

		String username = principal.getName();
		model.addAttribute("username", username);

		return DISPLAY_USER_DASHBOARD_PAGE;
	}

	/*------USER PASSWORD RESET SECTION --------*/

	// get the password reset form
	@GetMapping("/request-password-reset")
	public String getPasswordResetFrm(Model model) {

		log.info("Calling the getPasswordResetFrm proc...................");

		model.addAttribute("resetPassword", new PasswordResetTokenDTO());

		return DISPLAY_PASSWORD_RESET_REQUEST_PAGE;
	}

	@PostMapping("/forgot-password")
	public String processForgotPassword(@RequestParam("emailAddress") String emailAddress,
			RedirectAttributes redirectAttributes) {

		log.info("@@@@Calling the processForgotPassword proc...................");

		_authService.processForgotPassword(emailAddress);

		redirectAttributes.addFlashAttribute("successMessage", "Password reset link has been sent to your email.");

		return DISPLAY_PASSWORD_RESET_NOTICE_PAGE;
	}

	@GetMapping("/reset-password")
	public String showResetPasswordForm(@RequestParam String token, Model model) {

		log.info("@@@@Calling the showResetPasswordForm proc...................");

		PasswordResetTokenDTO dto = new PasswordResetTokenDTO();

		dto.setToken(token);

		model.addAttribute("resetPasswordRequest", dto);

		return DISPLAY_PASSWORD_RESET_PAGE;
	}

	@PostMapping("/reset-password")
	public String resetPassword(@Valid @ModelAttribute("resetPasswordRequest") PasswordResetTokenDTO dto,
			BindingResult result, RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			result.getAllErrors().forEach(error -> {
				log.info("@@@ Validation error: {}", error);
			});

			return DISPLAY_PASSWORD_RESET_PAGE;
		}
		_authService.saveNewPassword(dto);

		redirectAttributes.addFlashAttribute("successMessage", "Password reset successfully.");

		return "redirect:/user/login";
	}

	/*------END OF USER PASSWORD RESET SECTION --------*/

}
