package com.clouddesk.organization;

class OrganizationInvitationNotFoundException extends RuntimeException {

    OrganizationInvitationNotFoundException() {
        super("Organization invitation was not found");
    }
}
