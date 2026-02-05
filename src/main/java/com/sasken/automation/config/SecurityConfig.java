package com.sasken.automation.config;


import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;


@Configuration
public class SecurityConfig {
	  @Bean
	    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

	        http
	            .csrf(csrf -> csrf.disable())
	            .authorizeHttpRequests(auth -> auth
	            		.requestMatchers( "/", 
	                            "/index.html",
	                            "/style.css",    
	                            "/css/**",
	                            "/js/**",
	                            "/images/**").permitAll()
	            	    .requestMatchers("/health", "/error").permitAll()
	            	    .requestMatchers("/dpm/**").permitAll()
	            	    .anyRequest().authenticated()
	            	
	            )
	            .oauth2Login(Customizer.withDefaults())
	            .logout(Customizer.withDefaults());

	        return http.build();
	    }
}

