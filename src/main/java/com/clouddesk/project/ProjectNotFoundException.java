package com.clouddesk.project;

class ProjectNotFoundException extends RuntimeException {

    ProjectNotFoundException() {
        super("Project not found");
    }
}
