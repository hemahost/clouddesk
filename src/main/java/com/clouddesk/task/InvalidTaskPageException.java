package com.clouddesk.task;

class InvalidTaskPageException extends RuntimeException {

    InvalidTaskPageException() {
        super("Page must be zero or greater and size must be between 1 and 100");
    }
}
