package com.clouddesk.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.clouddesk.user.UserResponse;
import com.clouddesk.user.UserService;

@Service
public class AuthService {

    private final PasswordEncoder passwordEncoder;
    private final UserService userService;

    public AuthService(PasswordEncoder passwordEncoder, UserService userService) {
        this.passwordEncoder = passwordEncoder;
        this.userService = userService;
    }

    public UserResponse register(RegisterRequest request) {
        String passwordHash = passwordEncoder.encode(request.password());
        return userService.registerUser(request.name(), request.email(), passwordHash);
    }
}
