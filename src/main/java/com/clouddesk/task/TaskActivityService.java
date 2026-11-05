package com.clouddesk.task;

import java.time.Instant;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import com.clouddesk.common.api.PageResponse;
import com.clouddesk.organization.OrganizationAccessService;
import com.clouddesk.project.ProjectAccessService;
import com.clouddesk.user.User;
import com.clouddesk.user.UserRepository;

@Service
public class TaskActivityService {

    private final TaskActivityRepository activityRepository;
    private final TaskAccessService taskAccessService;
    private final OrganizationAccessService organizationAccessService;
    private final ProjectAccessService projectAccessService;
    private final UserRepository userRepository;

    public TaskActivityService(
            TaskActivityRepository activityRepository,
            TaskAccessService taskAccessService,
            OrganizationAccessService organizationAccessService,
            ProjectAccessService projectAccessService,
            UserRepository userRepository) {
        this.activityRepository = activityRepository;
        this.taskAccessService = taskAccessService;
        this.organizationAccessService = organizationAccessService;
        this.projectAccessService = projectAccessService;
        this.userRepository = userRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            Task task,
            Long actorUserId,
            TaskActivityType type,
            String description) {
        User actor = userRepository.getReferenceById(actorUserId);
        activityRepository.save(new TaskActivity(
                task, actor, type, description, Instant.now()));
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskActivityResponse> getActivities(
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
                activityRepository.findAllByTask_IdOrderByCreatedAtDescIdDesc(
                        task.getId(), TaskPagination.pageRequest(page, size)),
                TaskActivityResponse::from);
    }
}
