package com.clouddesk.task;

class TaskCommentNotFoundException extends RuntimeException {

    TaskCommentNotFoundException() {
        super("Task comment was not found");
    }
}
