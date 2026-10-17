package com.clouddesk.auth;

public record AuthenticatedUserResponse(Long id, String name, String email) {

    static AuthenticatedUserResponse from(CloudDeskUserPrincipal principal) {
        return new AuthenticatedUserResponse(principal.id(), principal.name(), principal.email());
    }
}
