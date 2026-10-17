package com.clouddesk.user;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
class UserServiceIntegrationTests {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Test
    @Transactional
    void returnsStoredUsersWithoutEmail() {
        User saved = userRepository.save(new User(
                "Ada Lovelace",
                "ada@example.com",
                "{noop}test-password"));

        assertTrue(userService.getUsers(0, 20, "id", "asc").content()
                .contains(new UserResponse(saved.getId(), "Ada Lovelace")));
    }
}
