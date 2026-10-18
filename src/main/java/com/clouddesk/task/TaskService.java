package com.clouddesk.task;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.clouddesk.organization.OrganizationAccessService;
import com.clouddesk.organization.OrganizationMembershipRepository;
import com.clouddesk.project.Project;
import com.clouddesk.project.ProjectAccessService;
import com.clouddesk.project.ProjectStatus;
import com.clouddesk.user.User;

@Service
public class TaskService {

    private static final TaskPriority DEFAULT_PRIORITY = TaskPriority.MEDIUM;

    private final TaskRepository taskRepository;
    private final TaskAccessService taskAccessService;
    private final OrganizationAccessService organizationAccessService;
    private final OrganizationMembershipRepository membershipRepository;
    private final ProjectAccessService projectAccessService;

    public TaskService(
            TaskRepository taskRepository,
            TaskAccessService taskAccessService,
            OrganizationAccessService organizationAccessService,
            OrganizationMembershipRepository membershipRepository,
            ProjectAccessService projectAccessService) {
        this.taskRepository = taskRepository;
        this.taskAccessService = taskAccessService;
        this.organizationAccessService = organizationAccessService;
        this.membershipRepository = membershipRepository;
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
        Task task = taskRepository.saveAndFlush(new Task(
                project,
                request.title(),
                normalizeDescription(request.description()),
                request.priority() == null ? DEFAULT_PRIORITY : request.priority(),
                resolveAssignee(organizationId, request.assigneeUserId()),
                request.dueDate(),
                now));
        return TaskResponse.from(task);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasks(
            Long callerId,
            Long organizationId,
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            Long assigneeUserId) {
        organizationAccessService.requireMember(organizationId, callerId);
        Project project = projectAccessService.requireProject(organizationId, projectId);
        if (assigneeUserId != null) {
            resolveAssignee(organizationId, assigneeUserId);
        }
        return taskRepository.findProjectTasks(project.getId(), status, priority, assigneeUserId).stream()
                .map(TaskResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse getTask(
            Long callerId,
            Long organizationId,
            Long projectId,
            Long taskId) {
        organizationAccessService.requireMember(organizationId, callerId);
        projectAccessService.requireProject(organizationId, projectId);
        return TaskResponse.from(taskAccessService.requireTask(organizationId, projectId, taskId));
    }

    @Transactional
    public TaskResponse updateTask(
            Long callerId,
            Long organizationId,
            Long projectId,
            Long taskId,
            UpdateTaskRequest request) {
        Task task = requireMutableTask(callerId, organizationId, projectId, taskId);
        requireCurrentVersion(task, request.version());
        task.updateDetails(
                request.title(),
                normalizeDescription(request.description()),
                request.priority(),
                resolveAssignee(organizationId, request.assigneeUserId()),
                request.dueDate(),
                Instant.now());
        taskRepository.flush();
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse updateStatus(
            Long callerId,
            Long organizationId,
            Long projectId,
            Long taskId,
            UpdateTaskStatusRequest request) {
        Task task = requireMutableTask(callerId, organizationId, projectId, taskId);
        requireCurrentVersion(task, request.version());
        task.updateStatus(request.status(), Instant.now());
        taskRepository.flush();
        return TaskResponse.from(task);
    }

    @Transactional
    public void deleteTask(
            Long callerId,
            Long organizationId,
            Long projectId,
            Long taskId,
            Long version) {
        Task task = requireMutableTask(callerId, organizationId, projectId, taskId);
        requireCurrentVersion(task, version);
        taskRepository.delete(task);
    }

    private Task requireMutableTask(
            Long callerId,
            Long organizationId,
            Long projectId,
            Long taskId) {
        organizationAccessService.requireManager(organizationId, callerId);
        Project project = projectAccessService.requireProject(organizationId, projectId);
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            throw new ArchivedProjectTaskException();
        }
        return taskAccessService.requireTask(organizationId, projectId, taskId);
    }

    private User resolveAssignee(Long organizationId, Long assigneeUserId) {
        if (assigneeUserId == null) {
            return null;
        }
        return membershipRepository.findByOrganization_IdAndUser_Id(organizationId, assigneeUserId)
                .map(membership -> membership.getUser())
                .orElseThrow(InvalidTaskAssigneeException::new);
    }

    private void requireCurrentVersion(Task task, Long requestedVersion) {
        if (!Objects.equals(task.getVersion(), requestedVersion)) {
            throw new StaleTaskVersionException();
        }
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }
}
