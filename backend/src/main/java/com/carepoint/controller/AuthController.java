package com.carepoint.backend.controller;

import com.carepoint.backend.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public Map<String, Object> register(@Valid @RequestBody AuthService.RegisterRequest input) {
        return authService.register(input);
    }

    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody AuthService.LoginRequest input) {
        return authService.login(input);
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(Authentication authentication) {
        return authService.logout(authentication);
    }
}
