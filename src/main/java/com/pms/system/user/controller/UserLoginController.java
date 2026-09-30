package com.pms.system.user.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

@Controller
@Slf4j
@RequestMapping("/user")
public class UserLoginController {

	// setting the static variable for the form call
	private static String DISPLAY_LOGIN_FORM = "login/login-form";
	private static String DISPLAY_USER_DASHBOARD_PAGE = "layouts/dashboard";
	
	//load user login form
	@GetMapping("/login")
	public String showUserLoginForm() {
		
		//logger
		log.info("Show user login form");
		
		return DISPLAY_LOGIN_FORM;
	}
	
	//calling the dashboard after validating the user credential
	@GetMapping("/dashboard")
	public String getDashboard(Model model, Principal principal, HttpServletRequest request) {

		log.info("@@@@Calling the getDashboard proc...................");

		String username = principal.getName();
		model.addAttribute("username", username);

		return DISPLAY_USER_DASHBOARD_PAGE;
	}
}
