package com.travelmate.service;

import com.travelmate.dto.AuthDtos.AuthResponse;
import com.travelmate.dto.AuthDtos.LoginRequest;
import com.travelmate.dto.AuthDtos.RegisterRequest;

public interface AuthService {
    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    void logout(String bearerToken);
}
