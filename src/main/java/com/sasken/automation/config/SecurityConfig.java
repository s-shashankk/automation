package com.sasken.automation.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;


@Configuration
public class SecurityConfig {
	
	 @Bean
	    public WebSecurityCustomizer webSecurityCustomizer() {
	        return (web) -> web.ignoring()
	            .requestMatchers(PathRequest.toStaticResources().atCommonLocations())
	            .requestMatchers(
	                "/style.css",
	                "/favicon.ico"
	            );
	    }

	    @Bean
	    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

	        http
	            .csrf(csrf -> csrf.disable())
	            .authorizeHttpRequests(auth -> auth

	                // Public endpoints
	                .requestMatchers(
	                    "/",
	                    "/index.html",
	                    "/health",
	                    "/error",
	                    "/dpm/**",
	                    "/update"
	                ).permitAll()

	                .anyRequest().authenticated()
	            )
	            .oauth2Login(Customizer.withDefaults())
	            .logout(Customizer.withDefaults());

	        return http.build();
  }
}

