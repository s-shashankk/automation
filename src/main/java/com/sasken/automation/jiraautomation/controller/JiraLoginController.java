package com.sasken.automation.jiraautomation.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sasken.automation.jiraautomation.dto.JiraLoginRequest;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/jira")
public class JiraLoginController {
	   @PostMapping("/login")
	    public String login(
	        @RequestBody JiraLoginRequest req,
	        HttpSession session) {

	        session.setAttribute("coreId", req.getCoreId());
	        session.setAttribute("password", req.getPassword());

	        return "Jira Login Successful";
	    }
	   
	   @GetMapping("/check")
	   public boolean check(HttpSession session) {
	       return session.getAttribute("coreId") != null;
	   }
}
