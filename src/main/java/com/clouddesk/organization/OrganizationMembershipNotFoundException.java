package com.clouddesk.organization;

class OrganizationMembershipNotFoundException extends RuntimeException {

    OrganizationMembershipNotFoundException() {
        super("Organization membership was not found");
    }
}
