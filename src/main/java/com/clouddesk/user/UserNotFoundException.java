package com.clouddesk.user;

class UserNotFoundException extends RuntimeException {

    UserNotFoundException(Long id) {
        super("User " + id + " was not found");
    }
}
