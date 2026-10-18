package com.clouddesk.organization;

import java.time.Instant;

public record OrganizationResponse(
        Long id,
        String name,
        MembershipRole role,
        Instant createdAt) {

    static OrganizationResponse from(OrganizationMembership membership) {
        Organization organization = membership.getOrganization();
        return new OrganizationResponse(
                organization.getId(),
                organization.getName(),
                membership.getRole(),
                organization.getCreatedAt());
    }
}
