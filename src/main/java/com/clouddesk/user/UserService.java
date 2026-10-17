package com.clouddesk.user;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<UserResponse> getUsers() {
        return userRepository.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }

    public UserResponse getUser(Long id) {
        return userRepository.findById(id)
                .map(UserResponse::from)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    public UserResponse createUser(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        try {
            User saved = userRepository.saveAndFlush(new User(request.name().trim(), email));
            return UserResponse.from(saved);
        } catch (DataIntegrityViolationException exception) {
            if (isUniqueViolation(exception)) {
                throw new DuplicateEmailException();
            }
            throw exception;
        }
    }

    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        user.update(request.name().trim(), email);

        try {
            userRepository.flush();
            return UserResponse.from(user);
        } catch (DataIntegrityViolationException exception) {
            if (isUniqueViolation(exception)) {
                throw new DuplicateEmailException();
            }
            throw exception;
        }
    }

    @Transactional
    public void deleteUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
        userRepository.delete(user);
    }

    private boolean isUniqueViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
