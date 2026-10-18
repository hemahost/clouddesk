package com.clouddesk.team;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.clouddesk.organization.OrganizationAccessService;
import com.clouddesk.organization.OrganizationMembership;

@Service
public class TeamMembershipService {

    private final TeamMembershipRepository teamMembershipRepository;
    private final OrganizationAccessService organizationAccessService;
    private final TeamAccessService teamAccessService;

    public TeamMembershipService(
            TeamMembershipRepository teamMembershipRepository,
            OrganizationAccessService organizationAccessService,
            TeamAccessService teamAccessService) {
        this.teamMembershipRepository = teamMembershipRepository;
        this.organizationAccessService = organizationAccessService;
        this.teamAccessService = teamAccessService;
    }

    @Transactional
    public TeamMemberResponse addMember(
            Long callerId,
            Long organizationId,
            Long teamId,
            AddTeamMemberRequest request) {
        organizationAccessService.requireManager(organizationId, callerId);
        Team team = teamAccessService.requireTeam(organizationId, teamId);
        OrganizationMembership targetMembership = organizationAccessService.getMembership(
                organizationId, request.userId());
        if (teamMembershipRepository.existsByTeam_IdAndOrganizationMembership_Id(
                teamId, targetMembership.getId())) {
            throw new DuplicateTeamMembershipException();
        }

        try {
            TeamMembership membership = teamMembershipRepository.saveAndFlush(
                    new TeamMembership(team, targetMembership, Instant.now()));
            return TeamMemberResponse.from(membership);
        } catch (DataIntegrityViolationException exception) {
            if (isUniqueViolation(exception)) {
                throw new DuplicateTeamMembershipException();
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<TeamMemberResponse> getMembers(
            Long callerId,
            Long organizationId,
            Long teamId) {
        organizationAccessService.requireMember(organizationId, callerId);
        Team team = teamAccessService.requireTeam(organizationId, teamId);
        return teamMembershipRepository
                .findAllByTeam_IdOrderByOrganizationMembership_User_NameAsc(team.getId()).stream()
                .map(TeamMemberResponse::from)
                .toList();
    }

    @Transactional
    public void removeMember(
            Long callerId,
            Long organizationId,
            Long teamId,
            Long memberUserId) {
        organizationAccessService.requireManager(organizationId, callerId);
        Team team = teamAccessService.requireTeam(organizationId, teamId);
        TeamMembership membership = teamMembershipRepository
                .findByTeam_IdAndOrganizationMembership_User_Id(team.getId(), memberUserId)
                .orElseThrow(TeamMemberNotFoundException::new);
        teamMembershipRepository.delete(membership);
    }

    private boolean isUniqueViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
