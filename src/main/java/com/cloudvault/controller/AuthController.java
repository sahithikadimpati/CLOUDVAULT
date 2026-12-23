package com.cloudvault.controller;

import com.cloudvault.dto.AuthTokenResponse;
import com.cloudvault.dto.LoginRequest;
import com.cloudvault.dto.LogoutRequest;
import com.cloudvault.dto.LogoutResponse;
import com.cloudvault.dto.RefreshTokenRequest;
import com.cloudvault.dto.RegisterRequest;

import com.cloudvault.entity.UserAccount;

import com.cloudvault.service.AuthService;
import com.cloudvault.service.UserAccountService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserAccountService userAccountService;
    private final AuthService authService;

    public AuthController(
            UserAccountService userAccountService,
            AuthService authService
    ) {
        this.userAccountService = userAccountService;
        this.authService = authService;
    }

    // REGISTER
    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @Valid @RequestBody RegisterRequest request
    ) {

        UserAccount user = userAccountService.registerUser(
                request.getUsername(),
                request.getEmail(),
                request.getPassword()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                        "message", "User registered successfully",
                        "userId", user.getId(),
                        "username", user.getUsername(),
                        "email", user.getEmail(),
                        "role", user.getRole(),
                        "createdAt", user.getCreatedAt()
                ));
    }

    // LOGIN
    @PostMapping("/login")
    public ResponseEntity<AuthTokenResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {

        AuthTokenResponse response = authService.login(
                request.username(),
                request.password()
        );

        return ResponseEntity.ok(response);
    }

    // REFRESH ACCESS TOKEN
    @PostMapping("/refresh")
    public ResponseEntity<AuthTokenResponse> refresh(
            @Valid @RequestBody RefreshTokenRequest request
    ) {

        AuthTokenResponse response =
                authService.refresh(request.refreshToken());

        return ResponseEntity.ok(response);
    }

    // LOGOUT
    @PostMapping("/logout")
    public ResponseEntity<LogoutResponse> logout(
            @Valid @RequestBody LogoutRequest request
    ) {

        authService.logout(request.refreshToken());

        return ResponseEntity.ok(
                new LogoutResponse("Logged out successfully")
        );
    }
}