package com.clouddesk.user;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<UserResponse> getUsers() {
        return userRepository.findAll().stream()
                .map(user -> new UserResponse(user.getId(), user.getName()))
                .toList();
    }

    public UserResponse createUser(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        User saved = userRepository.save(new User(request.name().trim(), email));
        return new UserResponse(saved.getId(), saved.getName());
    }
}
