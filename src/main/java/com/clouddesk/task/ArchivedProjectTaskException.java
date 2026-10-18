package com.clouddesk.task;

class ArchivedProjectTaskException extends RuntimeException {

    ArchivedProjectTaskException() {
        super("Tasks cannot be created in an archived project");
    }
}
