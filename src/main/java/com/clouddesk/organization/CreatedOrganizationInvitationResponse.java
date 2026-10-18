package com.clouddesk.organization;

public record CreatedOrganizationInvitationResponse(
        OrganizationInvitationResponse invitation,
        String token) {

    static CreatedOrganizationInvitationResponse from(
            OrganizationInvitation invitation,
            String token) {
        return new CreatedOrganizationInvitationResponse(
                OrganizationInvitationResponse.from(invitation),
                token);
    }

    @Override
    public String toString() {
        return "CreatedOrganizationInvitationResponse[invitation=%s, token=[REDACTED]]"
                .formatted(invitation);
    }
}
