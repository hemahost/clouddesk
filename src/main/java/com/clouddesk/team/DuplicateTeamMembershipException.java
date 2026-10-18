package com.clouddesk.team;

class DuplicateTeamMembershipException extends RuntimeException {

    DuplicateTeamMembershipException() {
        super("The user is already a member of this team");
    }
}
