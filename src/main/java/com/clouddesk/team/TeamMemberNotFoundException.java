package com.clouddesk.team;

class TeamMemberNotFoundException extends RuntimeException {

    TeamMemberNotFoundException() {
        super("Team member not found");
    }
}
