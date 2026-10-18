package com.clouddesk.task;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.clouddesk.auth.CloudDeskUserPrincipal;

@RestController
@RequestMapping("/api/organizations/{organizationId}/projects/{projectId}/tasks/{taskId}/comments")
public class TaskCommentController {

    private final TaskCommentService commentService;

    public TaskCommentController(TaskCommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping
    public ResponseEntity<TaskCommentResponse> createComment(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            @Valid @RequestBody CreateTaskCommentRequest request) {
        TaskCommentResponse created = commentService.createComment(
                principal.id(), organizationId, projectId, taskId, request);
        return ResponseEntity.created(URI.create(
                "/api/organizations/%d/projects/%d/tasks/%d/comments/%d"
                        .formatted(organizationId, projectId, taskId, created.id())))
                .body(created);
    }

    @GetMapping
    public List<TaskCommentResponse> getComments(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @PathVariable Long taskId) {
        return commentService.getComments(principal.id(), organizationId, projectId, taskId);
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long projectId,
            @PathVariable Long taskId,
            @PathVariable Long commentId) {
        commentService.deleteComment(principal.id(), organizationId, projectId, taskId, commentId);
        return ResponseEntity.noContent().build();
    }
}
