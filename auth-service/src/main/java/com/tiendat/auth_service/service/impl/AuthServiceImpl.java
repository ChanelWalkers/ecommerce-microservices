package com.tiendat.auth_service.service.impl;

import com.tiendat.auth_service.dto.request.LoginRequest;
import com.tiendat.auth_service.dto.request.RefreshTokenRequest;
import com.tiendat.auth_service.dto.response.TokenResponse;
import com.tiendat.auth_service.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class AuthServiceImpl implements AuthService {
    private final RestClient restClient = RestClient.create();
    private final Keycloak keycloak;

    @Value("${keycloak.auth-server-url}")
    private String serverUrl;

    @Value("${keycloak.realm}")
    private String realm;

    @Value("${keycloak.resource}")
    private String clientId;

    @Value("${keycloak.credentials.secret}")
    private String clientSecret;

    public AuthServiceImpl(Keycloak keycloak) {
        this.keycloak = keycloak;
    }


    @Override
    public TokenResponse login(LoginRequest request) {
        String tokenUrl = String.format("%s/realms/%s/protocol/openid-connect/token", serverUrl, realm);

        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("grant_type", "password");
        formData.add("client_id", clientId);
        formData.add("client_secret", clientSecret);
        formData.add("username", request.getUsername());
        formData.add("password", request.getPassword());
        formData.add("scope", "openid profile email");
        try {
            return restClient.post()
                    .uri(tokenUrl)
                    .body(formData)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .retrieve()
                    .body(TokenResponse.class);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sai tài khoản hoặc mật khẩu");
            }
            throw new ResponseStatusException(e.getStatusCode(), "Lỗi xác thực từ Keycloak: " + e.getResponseBodyAsString());
        }
    }

    @Override
    public TokenResponse refresh(RefreshTokenRequest request) {
        String tokenUrl = String.format("%s/realms/%s/protocol/openid-connect/token", serverUrl, realm);
        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("client_id", clientId);
        formData.add("client_secret", clientSecret);
        formData.add("grant_type", "refresh_token");
        formData.add("refresh_token", request.refreshToken());

        try {
            return restClient.post()
                    .uri(tokenUrl)
                    .body(formData)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .retrieve()
                    .body(TokenResponse.class);
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token khong hop le");
            }
            throw new ResponseStatusException(ex.getStatusCode(), "Lỗi xác thực từ Keycloak: " + ex.getResponseBodyAsString());
        }
    }

    @Override
    public void logout(RefreshTokenRequest request) {
        String tokenUrl = String.format("%s/realms/%s/protocol/openid-connect/logout", serverUrl, realm);
        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("client_id", clientId);
        formData.add("client_secret", clientSecret);
        formData.add("refresh_token", request.refreshToken());
        try {
            restClient.post()
                    .uri(tokenUrl)
                    .body(formData)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException ex) {
            throw new ResponseStatusException(ex.getStatusCode(), "Lỗi xác thực từ Keycloak: " + ex.getResponseBodyAsString());
        }
    }

    @Override
    public void forgotPassword(String email) {
        List<UserRepresentation> users = keycloak.realm(realm)
                .users()
                .searchByEmail(email, true);
        if (users.isEmpty()) {
            return;
        }
        String userId = users.get(0).getId();
        keycloak.realm(realm)
                .users()
                .get(userId)
                .executeActionsEmail(List.of("UPDATE_PASSWORD"));
    }
}
