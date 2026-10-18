package com.clouddesk.project;

import java.time.Instant;

import com.clouddesk.team.Team;

public record ProjectResponse(
        Long id,
        Long organizationId,
        Long teamId,
        String teamName,
        String name,
        String description,
        ProjectStatus status,
        Instant createdAt,
        Instant updatedAt) {

    static ProjectResponse from(Project project) {
        Team team = project.getTeam();
        return new ProjectResponse(
                project.getId(),
                project.getOrganization().getId(),
                team == null ? null : team.getId(),
                team == null ? null : team.getName(),
                project.getName(),
                project.getDescription(),
                project.getStatus(),
                project.getCreatedAt(),
                project.getUpdatedAt());
    }
}
