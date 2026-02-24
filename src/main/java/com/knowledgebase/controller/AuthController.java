package com.knowledgebase.controller;

import com.knowledgebase.dto.Dtos;
import com.knowledgebase.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Register and login endpoints")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new user account")
    public ResponseEntity<Dtos.ApiResponse<Dtos.AuthResponse>> register(
            @Valid @RequestBody Dtos.RegisterRequest request) {
        Dtos.AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Dtos.ApiResponse.ok("User registered successfully", response));
    }

    @PostMapping("/login")
    @Operation(summary = "Login and receive a JWT token")
    public ResponseEntity<Dtos.ApiResponse<Dtos.AuthResponse>> login(
            @Valid @RequestBody Dtos.LoginRequest request) {
        Dtos.AuthResponse response = authService.login(request);
        return ResponseEntity.ok(Dtos.ApiResponse.ok("Login successful", response));
    }
}