package com.clouddesk.team;

class DuplicateTeamNameException extends RuntimeException {

    DuplicateTeamNameException() {
        super("A team with this name already exists in the organization");
    }
}
