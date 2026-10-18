package com.clouddesk.team;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.clouddesk.organization.OrganizationAccessService;
import com.clouddesk.organization.OrganizationMembership;

@Service
public class TeamService {

    private final TeamRepository teamRepository;
    private final OrganizationAccessService organizationAccessService;
    private final TeamAccessService teamAccessService;

    public TeamService(
            TeamRepository teamRepository,
            OrganizationAccessService organizationAccessService,
            TeamAccessService teamAccessService) {
        this.teamRepository = teamRepository;
        this.organizationAccessService = organizationAccessService;
        this.teamAccessService = teamAccessService;
    }

    @Transactional
    public TeamResponse createTeam(Long callerId, Long organizationId, CreateTeamRequest request) {
        OrganizationMembership membership = organizationAccessService.requireManager(
                organizationId, callerId);
        String name = request.name().trim();
        String nameKey = name.toLowerCase(Locale.ROOT);
        if (teamRepository.existsByOrganization_IdAndNameKey(organizationId, nameKey)) {
            throw new DuplicateTeamNameException();
        }

        try {
            Team team = teamRepository.saveAndFlush(
                    new Team(membership.getOrganization(), name, Instant.now()));
            return TeamResponse.from(team);
        } catch (DataIntegrityViolationException exception) {
            if (isUniqueViolation(exception)) {
                throw new DuplicateTeamNameException();
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> getTeams(Long callerId, Long organizationId) {
        organizationAccessService.requireMember(organizationId, callerId);
        return teamRepository.findAllByOrganization_IdOrderByNameAsc(organizationId).stream()
                .map(TeamResponse::from)
                .toList();
    }

    @Transactional
    public TeamResponse updateTeam(
            Long callerId,
            Long organizationId,
            Long teamId,
            UpdateTeamRequest request) {
        organizationAccessService.requireManager(organizationId, callerId);
        Team team = teamAccessService.requireTeam(organizationId, teamId);
        String name = request.name().trim();
        String nameKey = name.toLowerCase(Locale.ROOT);
        if (teamRepository.existsByOrganization_IdAndNameKeyAndIdNot(
                organizationId, nameKey, teamId)) {
            throw new DuplicateTeamNameException();
        }

        try {
            team.updateName(name);
            teamRepository.flush();
            return TeamResponse.from(team);
        } catch (DataIntegrityViolationException exception) {
            if (isUniqueViolation(exception)) {
                throw new DuplicateTeamNameException();
            }
            throw exception;
        }
    }

    @Transactional
    public void deleteTeam(Long callerId, Long organizationId, Long teamId) {
        organizationAccessService.requireManager(organizationId, callerId);
        teamRepository.delete(teamAccessService.requireTeam(organizationId, teamId));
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
