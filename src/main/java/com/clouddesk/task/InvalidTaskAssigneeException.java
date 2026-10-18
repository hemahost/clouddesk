package com.clouddesk.task;

class InvalidTaskAssigneeException extends RuntimeException {

    InvalidTaskAssigneeException() {
        super("Task assignee must be a member of the organization");
    }
}
