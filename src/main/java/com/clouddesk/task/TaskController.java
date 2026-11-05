package com.clouddesk.task;

import java.net.URI;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.clouddesk.auth.CloudDeskUserPrincipal;
import com.clouddesk.common.api.PageResponse;

@RestController
@RequestMapping("/api/organizations/{organizationId}/projects/{projectId}/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping
    public ResponseEntity<TaskResponse> createTask(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @Valid @RequestBody CreateTaskRequest request) {
        TaskResponse created = taskService.createTask(
                principal.id(), organizationId, projectId, request);
        return ResponseEntity
                .created(URI.create("/api/organizations/%d/projects/%d/tasks/%d"
                        .formatted(organizationId, projectId, created.id())))
                .body(created);
    }

    @GetMapping
    public PageResponse<TaskResponse> getTasks(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Long assigneeUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return taskService.getTasks(
                principal.id(), organizationId, projectId, status, priority, assigneeUserId, page, size);
    }

    @GetMapping("/{taskId}")
    public TaskResponse getTask(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @PathVariable Long taskId) {
        return taskService.getTask(principal.id(), organizationId, projectId, taskId);
    }

    @PatchMapping("/{taskId}")
    public TaskResponse updateTask(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTaskRequest request) {
        return taskService.updateTask(
                principal.id(), organizationId, projectId, taskId, request);
    }

    @PatchMapping("/{taskId}/status")
    public TaskResponse updateTaskStatus(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTaskStatusRequest request) {
        return taskService.updateStatus(
                principal.id(), organizationId, projectId, taskId, request);
    }

    @DeleteMapping("/{taskId}")
    public ResponseEntity<Void> deleteTask(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            @RequestParam Long version) {
        taskService.deleteTask(principal.id(), organizationId, projectId, taskId, version);
        return ResponseEntity.noContent().build();
    }
}
