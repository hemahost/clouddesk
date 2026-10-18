package com.clouddesk.task;

class TaskNotFoundException extends RuntimeException {

    TaskNotFoundException() {
        super("Task was not found");
    }
}
