package com.clouddesk.organization;

class DuplicateOrganizationInvitationException extends RuntimeException {

    DuplicateOrganizationInvitationException() {
        super("A pending invitation already exists for this email");
    }
}
