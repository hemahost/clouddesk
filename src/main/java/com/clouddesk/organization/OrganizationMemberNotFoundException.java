package com.clouddesk.organization;

class OrganizationMemberNotFoundException extends RuntimeException {

    OrganizationMemberNotFoundException() {
        super("No user was found with that email");
    }
}
