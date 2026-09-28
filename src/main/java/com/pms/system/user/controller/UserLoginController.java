package com.pms.system.user.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import lombok.extern.slf4j.Slf4j;

@Controller
@Slf4j
@RequestMapping("/user")
public class UserLoginController {

	// setting the static variable for the form call
	private static String DISPLAY_LOGIN_FORM = "login/loginForm";
	
	//load user login form
	@GetMapping("/login")
	public String showUserLoginForm() {
		
		//logger
		log.info("Show user login form");
		
		return DISPLAY_LOGIN_FORM;
	}
}
