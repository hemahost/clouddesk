package com.clouddesk.task;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.clouddesk.organization.OrganizationAccessService;
import com.clouddesk.project.Project;
import com.clouddesk.project.ProjectAccessService;
import com.clouddesk.project.ProjectStatus;

@Service
public class TaskService {

    private static final TaskPriority DEFAULT_PRIORITY = TaskPriority.MEDIUM;

    private final TaskRepository taskRepository;
    private final OrganizationAccessService organizationAccessService;
    private final ProjectAccessService projectAccessService;

    public TaskService(
            TaskRepository taskRepository,
            OrganizationAccessService organizationAccessService,
            ProjectAccessService projectAccessService) {
        this.taskRepository = taskRepository;
        this.organizationAccessService = organizationAccessService;
        this.projectAccessService = projectAccessService;
    }

    @Transactional
    public TaskResponse createTask(
            Long callerId,
            Long organizationId,
            Long projectId,
            CreateTaskRequest request) {
        organizationAccessService.requireManager(organizationId, callerId);
        Project project = projectAccessService.requireProject(organizationId, projectId);
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            throw new ArchivedProjectTaskException();
        }

        Instant now = Instant.now();
        Task task = taskRepository.save(new Task(
                project,
                request.title(),
                normalizeDescription(request.description()),
                request.priority() == null ? DEFAULT_PRIORITY : request.priority(),
                now));
        return TaskResponse.from(task);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasks(
            Long callerId,
            Long organizationId,
            Long projectId) {
        organizationAccessService.requireMember(organizationId, callerId);
        Project project = projectAccessService.requireProject(organizationId, projectId);
        return taskRepository.findAllByProject_IdOrderByCreatedAtDescIdDesc(project.getId()).stream()
                .map(TaskResponse::from)
                .toList();
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }
}
