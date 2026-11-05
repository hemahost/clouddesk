package com.clouddesk.task;

import java.time.Instant;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.clouddesk.common.api.PageResponse;
import com.clouddesk.organization.MembershipRole;
import com.clouddesk.organization.OrganizationAccessService;
import com.clouddesk.organization.OrganizationMembership;
import com.clouddesk.project.Project;
import com.clouddesk.project.ProjectAccessService;
import com.clouddesk.project.ProjectStatus;

@Service
public class TaskCommentService {

    private final TaskCommentRepository commentRepository;
    private final TaskAccessService taskAccessService;
    private final OrganizationAccessService organizationAccessService;
    private final ProjectAccessService projectAccessService;
    private final TaskActivityService activityService;

    public TaskCommentService(
            TaskCommentRepository commentRepository,
            TaskAccessService taskAccessService,
            OrganizationAccessService organizationAccessService,
            ProjectAccessService projectAccessService,
            TaskActivityService activityService) {
        this.commentRepository = commentRepository;
        this.taskAccessService = taskAccessService;
        this.organizationAccessService = organizationAccessService;
        this.projectAccessService = projectAccessService;
        this.activityService = activityService;
    }

    @Transactional
    public TaskCommentResponse createComment(
            Long callerId,
            Long organizationId,
            Long projectId,
            Long taskId,
            CreateTaskCommentRequest request) {
        OrganizationMembership membership = organizationAccessService.requireMember(
                organizationId, callerId);
        requireActiveProject(organizationId, projectId);
        Task task = taskAccessService.requireTask(organizationId, projectId, taskId);
        TaskComment comment = commentRepository.saveAndFlush(new TaskComment(
                task, membership.getUser(), request.body(), Instant.now()));
        activityService.record(task, callerId, TaskActivityType.COMMENT_CREATED, "Comment added");
        return TaskCommentResponse.from(comment);
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskCommentResponse> getComments(
            Long callerId,
            Long organizationId,
            Long projectId,
            Long taskId,
            int page,
            int size) {
        organizationAccessService.requireMember(organizationId, callerId);
        projectAccessService.requireProject(organizationId, projectId);
        Task task = taskAccessService.requireTask(organizationId, projectId, taskId);
        return PageResponse.from(
                commentRepository.findAllByTask_IdOrderByCreatedAtAscIdAsc(
                        task.getId(), TaskPagination.pageRequest(page, size)),
                TaskCommentResponse::from);
    }

    @Transactional
    public void deleteComment(
            Long callerId,
            Long organizationId,
            Long projectId,
            Long taskId,
            Long commentId) {
        OrganizationMembership membership = organizationAccessService.requireMember(
                organizationId, callerId);
        requireActiveProject(organizationId, projectId);
        taskAccessService.requireTask(organizationId, projectId, taskId);
        TaskComment comment = commentRepository
                .findByIdAndTask_IdAndTask_Project_IdAndTask_Project_Organization_Id(
                        commentId, taskId, projectId, organizationId)
                .orElseThrow(TaskCommentNotFoundException::new);

        boolean isAuthor = comment.getAuthor() != null
                && comment.getAuthor().getId().equals(callerId);
        boolean isManager = membership.getRole() != MembershipRole.MEMBER;
        if (!isAuthor && !isManager) {
            throw new AccessDeniedException("Only the comment author or an organization manager may delete it");
        }
        activityService.record(
                comment.getTask(), callerId, TaskActivityType.COMMENT_DELETED, "Comment deleted");
        commentRepository.delete(comment);
    }

    private Project requireActiveProject(Long organizationId, Long projectId) {
        Project project = projectAccessService.requireProject(organizationId, projectId);
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            throw new ArchivedProjectTaskException();
        }
        return project;
    }
}
