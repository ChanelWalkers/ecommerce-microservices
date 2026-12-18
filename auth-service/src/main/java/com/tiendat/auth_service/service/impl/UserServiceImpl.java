package com.tiendat.auth_service.service.impl;

import com.tiendat.auth_service.dto.request.UserRegistrationDto;
import com.tiendat.auth_service.dto.response.UserResponse;
import com.tiendat.auth_service.service.UserService;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserServiceImpl implements UserService {
    @Value("${keycloak.realm}")
    private String realm;

    private final Keycloak keycloak;


    @Override
    public void createUser(UserRegistrationDto userDto) {
        UserRepresentation user = new UserRepresentation();
        user.setUsername(userDto.getUsername());
        user.setEnabled(true);
        user.setEmail(userDto.getEmail());
        user.setFirstName(userDto.getFirstName());
        user.setLastName(userDto.getLastName());

        CredentialRepresentation credentials = new CredentialRepresentation();
        credentials.setTemporary(false);
        credentials.setType(CredentialRepresentation.PASSWORD);
        credentials.setValue(userDto.getPassword());

        user.setCredentials(Collections.singletonList(credentials));

        Response response = keycloak.realm(realm).users().create(user);
        if(response.getStatus() != 201) {
            String errorResponse = response.readEntity(String.class);
            log.error("Create user error: {}", errorResponse);
            throw new RuntimeException("Khong the tao user trong keycloak");
        }
    }

    @Override
    public UserResponse getUserById(String userId) {
        UserRepresentation user = keycloak.realm(realm).users()
                .get(userId).toRepresentation();

        if(user == null) {
            return null;
        }

        return UserResponse.builder()
                .username(user.getUsername())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .id(user.getId())
                .email(user.getEmail())
                .build();
    }
}
