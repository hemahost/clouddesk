package com.clouddesk.team;

class TeamNotFoundException extends RuntimeException {

    TeamNotFoundException() {
        super("Team not found");
    }
}
