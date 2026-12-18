package com.tiendat.auth_service.service;

import com.tiendat.auth_service.dto.request.LoginRequest;
import com.tiendat.auth_service.dto.request.RefreshTokenRequest;
import com.tiendat.auth_service.dto.response.TokenResponse;

public interface AuthService {
    TokenResponse login(LoginRequest request);
    TokenResponse refresh(RefreshTokenRequest request);
    void logout(RefreshTokenRequest request);
    void forgotPassword(String email);
}
