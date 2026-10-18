package com.clouddesk.project;

import org.springframework.stereotype.Component;

@Component
public class ProjectAccessService {

    private final ProjectRepository projectRepository;

    public ProjectAccessService(ProjectRepository projectRepository) {
        this.projectRepository = projectRepository;
    }

    public Project requireProject(Long organizationId, Long projectId) {
        return projectRepository.findByIdAndOrganization_Id(projectId, organizationId)
                .orElseThrow(ProjectNotFoundException::new);
    }
}
