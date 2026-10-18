package com.clouddesk.task;

import java.time.Instant;

public record TaskCommentResponse(
        Long id,
        Long taskId,
        TaskCommentAuthorResponse author,
        String body,
        Instant createdAt) {

    static TaskCommentResponse from(TaskComment comment) {
        return new TaskCommentResponse(
                comment.getId(),
                comment.getTask().getId(),
                TaskCommentAuthorResponse.from(comment.getAuthor()),
                comment.getBody(),
                comment.getCreatedAt());
    }
}
