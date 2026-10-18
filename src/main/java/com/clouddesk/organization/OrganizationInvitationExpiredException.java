package com.clouddesk.organization;

class OrganizationInvitationExpiredException extends RuntimeException {

    OrganizationInvitationExpiredException() {
        super("Organization invitation has expired");
    }
}
