package com.sasken.automation.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;


@Configuration
public class SecurityConfig {
	  @Bean
	    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

		  http
	        .csrf(csrf -> csrf.disable())
	        .authorizeHttpRequests(auth -> auth

	            // ✅ ALWAYS public
	            .requestMatchers(
	                "/",
	                "/index.html",
	                "/style.css",
	                "/css/**",
	                "/js/**",
	                "/health",
	                "/error",
	                "/dpm/**",
	                "/update"
	            ).permitAll()

	            // 🔐 OAuth only when explicitly needed
	            .anyRequest().authenticated()
	        )

	        // ✅ OAuth enabled but NOT forced
	        .oauth2Login(oauth -> oauth
	            .loginPage("/")   // do NOT auto-redirect
	        )

	        .logout(logout -> logout.logoutSuccessUrl("/"));

	    return http.build();
  }
}

