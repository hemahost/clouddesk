package com.clouddesk.organization;

class InvalidMembershipRoleException extends RuntimeException {

    InvalidMembershipRoleException() {
        super("OWNER cannot be assigned through the member endpoint");
    }
}
