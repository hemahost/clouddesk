package com.clouddesk.user;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "name");

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public UserPageResponse getUsers(int page, int size, String sortBy, String direction) {
        if (page < 0) {
            throw new InvalidUserPageException("Page must be zero or greater");
        }
        if (size < 1 || size > 100) {
            throw new InvalidUserPageException("Size must be between 1 and 100");
        }
        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new InvalidUserPageException("sortBy must be id or name");
        }

        Sort.Direction sortDirection;
        try {
            sortDirection = Sort.Direction.fromString(direction);
        } catch (IllegalArgumentException exception) {
            throw new InvalidUserPageException("Direction must be asc or desc");
        }

        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(sortDirection, sortBy));
        return UserPageResponse.from(userRepository.findAll(pageRequest));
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
