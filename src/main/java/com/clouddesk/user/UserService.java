package com.clouddesk.user;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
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

    @Transactional(readOnly = true)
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

    @Transactional(readOnly = true)
    public UserResponse getUser(Long id) {
        return UserResponse.from(getRequiredUser(id));
    }

    @Transactional
    public UserResponse registerUser(String name, String email, String passwordHash) {
        User user = new User(normalizeName(name), normalizeEmail(email), passwordHash);
        return saveAndMap(user);
    }

    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = getRequiredUser(id);
        user.update(normalizeName(request.name()), normalizeEmail(request.email()));

        try {
            userRepository.flush();
            return UserResponse.from(user);
        } catch (DataIntegrityViolationException exception) {
            throw translateIntegrityViolation(exception);
        }
    }

    @Transactional
    public void deleteUser(Long id) {
        userRepository.delete(getRequiredUser(id));
    }

    @Transactional(readOnly = true)
    public User getRequiredUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(normalizeEmail(email));
    }

    private UserResponse saveAndMap(User user) {
        try {
            return UserResponse.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            throw translateIntegrityViolation(exception);
        }
    }

    private String normalizeName(String name) {
        return name.trim();
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private RuntimeException translateIntegrityViolation(DataIntegrityViolationException exception) {
        if (isUniqueViolation(exception)) {
            return new DuplicateEmailException();
        }
        return exception;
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
