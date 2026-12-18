package com.tiendat.auth_service.dto.request;

import lombok.*;

@NoArgsConstructor
@Getter
@Setter
@Builder
@AllArgsConstructor
public class LoginRequest {
    private String username;
    private String password;
}