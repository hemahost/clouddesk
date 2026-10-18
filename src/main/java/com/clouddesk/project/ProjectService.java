package com.clouddesk.project;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.clouddesk.organization.OrganizationAccessService;
import com.clouddesk.organization.OrganizationMembership;
import com.clouddesk.team.Team;
import com.clouddesk.team.TeamAccessService;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectAccessService projectAccessService;
    private final OrganizationAccessService organizationAccessService;
    private final TeamAccessService teamAccessService;

    public ProjectService(
            ProjectRepository projectRepository,
            ProjectAccessService projectAccessService,
            OrganizationAccessService organizationAccessService,
            TeamAccessService teamAccessService) {
        this.projectRepository = projectRepository;
        this.projectAccessService = projectAccessService;
        this.organizationAccessService = organizationAccessService;
        this.teamAccessService = teamAccessService;
    }

    @Transactional
    public ProjectResponse createProject(
            Long callerId,
            Long organizationId,
            CreateProjectRequest request) {
        OrganizationMembership membership = organizationAccessService.requireManager(
                organizationId, callerId);
        String name = request.name().trim();
        rejectDuplicateName(organizationId, name, null);
        Team team = resolveTeam(organizationId, request.teamId());
        Instant now = Instant.now();

        try {
            Project project = projectRepository.saveAndFlush(new Project(
                    membership.getOrganization(),
                    team,
                    name,
                    normalizeDescription(request.description()),
                    now));
            return ProjectResponse.from(project);
        } catch (DataIntegrityViolationException exception) {
            throw translateIntegrityViolation(exception);
        }
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getProjects(Long callerId, Long organizationId) {
        organizationAccessService.requireMember(organizationId, callerId);
        return projectRepository.findAllByOrganization_IdOrderByNameAsc(organizationId).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProject(Long callerId, Long organizationId, Long projectId) {
        organizationAccessService.requireMember(organizationId, callerId);
        return ProjectResponse.from(projectAccessService.requireProject(organizationId, projectId));
    }

    @Transactional
    public ProjectResponse updateProject(
            Long callerId,
            Long organizationId,
            Long projectId,
            UpdateProjectRequest request) {
        organizationAccessService.requireManager(organizationId, callerId);
        Project project = projectAccessService.requireProject(organizationId, projectId);
        String name = request.name().trim();
        rejectDuplicateName(organizationId, name, projectId);
        Team team = resolveTeam(organizationId, request.teamId());

        try {
            project.updateDetails(
                    name,
                    normalizeDescription(request.description()),
                    team,
                    Instant.now());
            projectRepository.flush();
            return ProjectResponse.from(project);
        } catch (DataIntegrityViolationException exception) {
            throw translateIntegrityViolation(exception);
        }
    }

    @Transactional
    public ProjectResponse updateStatus(
            Long callerId,
            Long organizationId,
            Long projectId,
            UpdateProjectStatusRequest request) {
        organizationAccessService.requireManager(organizationId, callerId);
        Project project = projectAccessService.requireProject(organizationId, projectId);
        project.updateStatus(request.status(), Instant.now());
        return ProjectResponse.from(project);
    }

    @Transactional
    public void deleteProject(Long callerId, Long organizationId, Long projectId) {
        organizationAccessService.requireManager(organizationId, callerId);
        projectRepository.delete(projectAccessService.requireProject(organizationId, projectId));
    }

    private Team resolveTeam(Long organizationId, Long teamId) {
        return teamId == null ? null : teamAccessService.requireTeam(organizationId, teamId);
    }

    private void rejectDuplicateName(Long organizationId, String name, Long excludedProjectId) {
        String nameKey = name.toLowerCase(Locale.ROOT);
        boolean duplicate = excludedProjectId == null
                ? projectRepository.existsByOrganization_IdAndNameKey(organizationId, nameKey)
                : projectRepository.existsByOrganization_IdAndNameKeyAndIdNot(
                        organizationId, nameKey, excludedProjectId);
        if (duplicate) {
            throw new DuplicateProjectNameException();
        }
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }

    private RuntimeException translateIntegrityViolation(DataIntegrityViolationException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
                return new DuplicateProjectNameException();
            }
        }
        return exception;
    }
}
