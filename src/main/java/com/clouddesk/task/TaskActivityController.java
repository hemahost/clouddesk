package com.clouddesk.task;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.clouddesk.auth.CloudDeskUserPrincipal;
import com.clouddesk.common.api.PageResponse;

@RestController
@RequestMapping("/api/organizations/{organizationId}/projects/{projectId}/tasks/{taskId}/activities")
public class TaskActivityController {

    private final TaskActivityService activityService;

    public TaskActivityController(TaskActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping
    public PageResponse<TaskActivityResponse> getActivities(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return activityService.getActivities(
                principal.id(), organizationId, projectId, taskId, page, size);
    }
}
