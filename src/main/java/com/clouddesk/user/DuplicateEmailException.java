package com.clouddesk.user;

class DuplicateEmailException extends RuntimeException {

    DuplicateEmailException() {
        super("A user with this email already exists");
    }
}
