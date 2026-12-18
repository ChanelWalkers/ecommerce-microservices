package com.tiendat.auth_service.controller;

import com.tiendat.auth_service.dto.request.LoginRequest;
import com.tiendat.auth_service.dto.request.RefreshTokenRequest;
import com.tiendat.auth_service.dto.response.TokenResponse;
import com.tiendat.auth_service.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping("/login")
    ResponseEntity<TokenResponse> login(@RequestBody LoginRequest request) {
        var response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh-token")
    ResponseEntity<TokenResponse> refresh(@RequestBody RefreshTokenRequest request) {
        var response = authService.refresh(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@RequestBody RefreshTokenRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/forgot-password")
    ResponseEntity<String> forgotPassword(String email) {
        authService.forgotPassword(email);
        return ResponseEntity.ok("Gui mail thanh cong");
    }
}
