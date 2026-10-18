package com.clouddesk.organization;

class OrganizationOwnershipException extends RuntimeException {

    OrganizationOwnershipException() {
        super("Transfer or delete owned organizations before deleting your account");
    }
}
