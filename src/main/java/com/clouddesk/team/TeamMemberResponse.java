package com.clouddesk.team;

import java.time.Instant;

import com.clouddesk.organization.MembershipRole;
import com.clouddesk.organization.OrganizationMembership;

public record TeamMemberResponse(
        Long userId,
        String name,
        String email,
        MembershipRole organizationRole,
        Instant joinedAt) {

    static TeamMemberResponse from(TeamMembership teamMembership) {
        OrganizationMembership organizationMembership = teamMembership.getOrganizationMembership();
        return new TeamMemberResponse(
                organizationMembership.getUser().getId(),
                organizationMembership.getUser().getName(),
                organizationMembership.getUser().getEmail(),
                organizationMembership.getRole(),
                teamMembership.getJoinedAt());
    }
}
