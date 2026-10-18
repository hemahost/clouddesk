package com.clouddesk.project;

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
@RequestMapping("/api/organizations/{organizationId}/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> createProject(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @Valid @RequestBody CreateProjectRequest request) {
        ProjectResponse created = projectService.createProject(
                principal.id(), organizationId, request);
        return ResponseEntity
                .created(URI.create("/api/organizations/%d/projects/%d"
                        .formatted(organizationId, created.id())))
                .body(created);
    }

    @GetMapping
    public List<ProjectResponse> getProjects(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId) {
        return projectService.getProjects(principal.id(), organizationId);
    }

    @GetMapping("/{projectId}")
    public ProjectResponse getProject(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId) {
        return projectService.getProject(principal.id(), organizationId, projectId);
    }

    @PatchMapping("/{projectId}")
    public ProjectResponse updateProject(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateProjectRequest request) {
        return projectService.updateProject(
                principal.id(), organizationId, projectId, request);
    }

    @PatchMapping("/{projectId}/status")
    public ProjectResponse updateProjectStatus(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateProjectStatusRequest request) {
        return projectService.updateStatus(
                principal.id(), organizationId, projectId, request);
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<Void> deleteProject(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId) {
        projectService.deleteProject(principal.id(), organizationId, projectId);
        return ResponseEntity.noContent().build();
    }
}
