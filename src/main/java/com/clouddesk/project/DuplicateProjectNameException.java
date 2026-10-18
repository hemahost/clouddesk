package com.clouddesk.project;

class DuplicateProjectNameException extends RuntimeException {

    DuplicateProjectNameException() {
        super("A project with this name already exists in the organization");
    }
}
