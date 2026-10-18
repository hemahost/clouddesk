package com.clouddesk.organization;

import java.time.Instant;

public record OrganizationMemberResponse(
        Long userId,
        String name,
        String email,
        MembershipRole role,
        Instant joinedAt) {

    static OrganizationMemberResponse from(OrganizationMembership membership) {
        return new OrganizationMemberResponse(
                membership.getUser().getId(),
                membership.getUser().getName(),
                membership.getUser().getEmail(),
                membership.getRole(),
                membership.getJoinedAt());
    }
}
