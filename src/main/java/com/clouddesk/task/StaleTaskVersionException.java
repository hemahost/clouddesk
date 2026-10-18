package com.clouddesk.task;

class StaleTaskVersionException extends RuntimeException {

    StaleTaskVersionException() {
        super("Task was changed by another request; reload it and try again");
    }
}
