package com.clouddesk.task;

class ArchivedProjectTaskException extends RuntimeException {

    ArchivedProjectTaskException() {
        super("Archived projects are read-only");
    }
}
