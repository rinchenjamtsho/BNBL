package com.pms.system.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import lombok.extern.slf4j.Slf4j;

@Controller
@Slf4j // this is for the logger
public class HomePageController {

	private static final String displayLoginForm = "login/login-form";

	// Show the login page at the application root
	@GetMapping("/")
	public String showHomePage() {

		log.info("Show login page from application root");

		return displayLoginForm;
	}

	//call login page
	@GetMapping("/Ok")
	public String showLoginPage() {

		log.info("Show login Page");
		
		return displayLoginForm;
	}

}
