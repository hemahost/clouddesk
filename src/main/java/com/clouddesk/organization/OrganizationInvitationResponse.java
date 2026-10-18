package com.clouddesk.organization;

import java.time.Instant;

public record OrganizationInvitationResponse(
        Long id,
        Long organizationId,
        String email,
        MembershipRole role,
        Long invitedByUserId,
        Instant createdAt,
        Instant expiresAt) {

    static OrganizationInvitationResponse from(OrganizationInvitation invitation) {
        return new OrganizationInvitationResponse(
                invitation.getId(),
                invitation.getOrganization().getId(),
                invitation.getEmail(),
                invitation.getRole(),
                invitation.getInvitedBy() == null ? null : invitation.getInvitedBy().getId(),
                invitation.getCreatedAt(),
                invitation.getExpiresAt());
    }
}
