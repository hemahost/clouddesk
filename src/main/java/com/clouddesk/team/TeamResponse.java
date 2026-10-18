package com.clouddesk.team;

import java.time.Instant;

public record TeamResponse(
        Long id,
        Long organizationId,
        String name,
        Instant createdAt) {

    static TeamResponse from(Team team) {
        return new TeamResponse(
                team.getId(),
                team.getOrganization().getId(),
                team.getName(),
                team.getCreatedAt());
    }
}
