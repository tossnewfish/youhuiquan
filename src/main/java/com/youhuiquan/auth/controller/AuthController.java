package com.youhuiquan.auth.controller;

import com.youhuiquan.auth.dto.AuthResponse;
import com.youhuiquan.auth.dto.LoginRequest;
import com.youhuiquan.auth.dto.RegisterRequest;
import com.youhuiquan.auth.service.AuthService;
import com.youhuiquan.common.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok("Register success", authService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok("Login success", authService.login(request));
    }
}
