package com.example.demo.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.entity.LoginEntity;
import com.example.demo.service.LoginService;

@RestController
@RequestMapping("/api")
@CrossOrigin("http://localhost:5173")
public class LoginController {
	@Autowired
	LoginService service;
	@PostMapping("/login")
	public String login(@RequestBody LoginEntity entity) {
		return service.login(entity);
		
	}
}
