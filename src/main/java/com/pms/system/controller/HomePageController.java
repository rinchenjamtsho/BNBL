package com.pms.system.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import lombok.extern.slf4j.Slf4j;

@Controller
@Slf4j // this is for the logger
public class HomePageController {

	// setting the static variable for the form call
	private static String DISPLAY_HOMEPAGE = "home";
	private static String DISPLAY_LOGIN_FORM = "login/login-form";

	// Show the login page at the application root
	@GetMapping("/")
	public String showHomePage() {

		log.info("Show login page from application root");

		return DISPLAY_LOGIN_FORM;
	}

	//call login page
	@GetMapping("/Ok")
	public String showLoginPage() {

		log.info("Show login Page");
		
		return DISPLAY_LOGIN_FORM;
	}

}
