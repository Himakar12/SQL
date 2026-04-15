package com.example.demo.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.demo.entity.LoginEntity;
import com.example.demo.repo.Loginrepo;
import com.example.demo.security.JwtService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class LoginService {

    private final Loginrepo loginrepo;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    public String login(LoginEntity requestEntity) {
        // Fetch user from DB by username
        LoginEntity savedEntity = loginrepo.findByUsername(requestEntity.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found: " + requestEntity.getUsername()));
           
        // DEBUG — remove after fixing
        System.out.println("Password from request  : " + passwordEncoder.encode(requestEntity.getPassword()));
        System.out.println("Password from DB       : " + savedEntity.getPassword());
        System.out.println("BCrypt match result    : " + passwordEncoder.matches(requestEntity.getPassword(), savedEntity.getPassword()));

        // Verify the password
        if (!passwordEncoder.matches(requestEntity.getPassword(), savedEntity.getPassword())) {
            throw new RuntimeException("Invalid credentials");
        }

        // Generate and return JWT token
        return jwtService.generateToken(savedEntity);
    }
}
