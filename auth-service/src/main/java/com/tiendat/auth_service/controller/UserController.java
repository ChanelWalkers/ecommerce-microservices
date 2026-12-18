package com.tiendat.auth_service.controller;

import com.tiendat.auth_service.dto.request.UserRegistrationDto;
import com.tiendat.auth_service.dto.response.UserResponse;
import com.tiendat.auth_service.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;


@RestController
@RequestMapping("/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @PostMapping("/register")
    ResponseEntity<String> createUser(@RequestBody UserRegistrationDto userDto) {
        userService.createUser(userDto);
        return new ResponseEntity<>("Tao tai khoan thanh cong", HttpStatus.CREATED);
    }

    @GetMapping("/me")
    ResponseEntity<UserResponse> getMe(Principal principal) {
        var response = userService.getUserById(principal.getName());
        return ResponseEntity.ok(response);
    }
}
