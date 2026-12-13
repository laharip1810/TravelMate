package com.travelmate.controller;

import com.travelmate.dto.AuthDtos.AuthResponse;
import com.travelmate.dto.AuthDtos.LoginRequest;
import com.travelmate.dto.AuthDtos.RegisterRequest;
import com.travelmate.dto.CommonDtos.MessageResponse;
import com.travelmate.service.AuthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Authentication")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/logout")
    public MessageResponse logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(authorization);
        return new MessageResponse("Logged out");
    }
}
