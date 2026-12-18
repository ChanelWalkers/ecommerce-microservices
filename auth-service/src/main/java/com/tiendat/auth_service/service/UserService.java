package com.tiendat.auth_service.service;

import com.tiendat.auth_service.dto.request.UserRegistrationDto;
import com.tiendat.auth_service.dto.response.UserResponse;
import org.keycloak.admin.client.resource.UserResource;

public interface UserService {
    void createUser(UserRegistrationDto userRegistrationDto);
    UserResponse getUserById(String userId);
}
