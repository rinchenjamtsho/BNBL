package com.pms.system.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import lombok.extern.slf4j.Slf4j;


@Controller
@Slf4j //this is for the logger
public class HomePageController {
	
	// setting the static variable for the form call
	private static String DISPLAY_HOMEPAGE = "home";
	
	//call the Home Page
	@GetMapping("/")
	public String showHomePage() {
		
		log.info("Calling the Hope Page");
		
		return DISPLAY_HOMEPAGE;
	}
}
