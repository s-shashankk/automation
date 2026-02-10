package com.sasken.automation.ui;

import org.springframework.web.bind.annotation.GetMapping;

public class UiController {
	 @GetMapping("/")
	    public String home() {
	        return "index"; // templates/index.html
	    }
}
