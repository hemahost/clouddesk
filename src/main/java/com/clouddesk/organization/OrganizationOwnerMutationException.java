package com.clouddesk.organization;

class OrganizationOwnerMutationException extends RuntimeException {

    OrganizationOwnerMutationException() {
        super("Transfer ownership before changing or removing an organization owner");
    }
}
