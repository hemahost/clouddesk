package com.clouddesk.team;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.clouddesk.auth.CloudDeskUserPrincipal;

@RestController
@RequestMapping("/api/organizations/{organizationId}/teams")
public class TeamController {

    private final TeamService teamService;
    private final TeamMembershipService teamMembershipService;

    public TeamController(
            TeamService teamService,
            TeamMembershipService teamMembershipService) {
        this.teamService = teamService;
        this.teamMembershipService = teamMembershipService;
    }

    @PostMapping
    public ResponseEntity<TeamResponse> createTeam(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @Valid @RequestBody CreateTeamRequest request) {
        TeamResponse created = teamService.createTeam(principal.id(), organizationId, request);
        return ResponseEntity
                .created(URI.create("/api/organizations/%d/teams/%d"
                        .formatted(organizationId, created.id())))
                .body(created);
    }

    @GetMapping
    public List<TeamResponse> getTeams(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId) {
        return teamService.getTeams(principal.id(), organizationId);
    }

    @PatchMapping("/{teamId}")
    public TeamResponse updateTeam(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long teamId,
            @Valid @RequestBody UpdateTeamRequest request) {
        return teamService.updateTeam(principal.id(), organizationId, teamId, request);
    }

    @DeleteMapping("/{teamId}")
    public ResponseEntity<Void> deleteTeam(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long teamId) {
        teamService.deleteTeam(principal.id(), organizationId, teamId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{teamId}/members")
    public ResponseEntity<TeamMemberResponse> addTeamMember(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long teamId,
            @Valid @RequestBody AddTeamMemberRequest request) {
        TeamMemberResponse created = teamMembershipService.addMember(
                principal.id(), organizationId, teamId, request);
        return ResponseEntity
                .created(URI.create("/api/organizations/%d/teams/%d/members/%d"
                        .formatted(organizationId, teamId, created.userId())))
                .body(created);
    }

    @GetMapping("/{teamId}/members")
    public List<TeamMemberResponse> getTeamMembers(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long teamId) {
        return teamMembershipService.getMembers(principal.id(), organizationId, teamId);
    }

    @DeleteMapping("/{teamId}/members/{memberUserId}")
    public ResponseEntity<Void> removeTeamMember(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long teamId,
            @PathVariable Long memberUserId) {
        teamMembershipService.removeMember(
                principal.id(), organizationId, teamId, memberUserId);
        return ResponseEntity.noContent().build();
    }
}
