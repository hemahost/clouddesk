package com.clouddesk.organization;

class DuplicateOrganizationMembershipException extends RuntimeException {

    DuplicateOrganizationMembershipException() {
        super("This user is already a member of the organization");
    }
}
