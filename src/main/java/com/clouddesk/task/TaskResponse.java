package com.clouddesk.task;

import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(
        Long id,
        Long projectId,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        TaskAssigneeResponse assignee,
        LocalDate dueDate,
        Instant createdAt,
        Instant updatedAt,
        Long version) {

    static TaskResponse from(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getProject().getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                TaskAssigneeResponse.from(task.getAssignee()),
                task.getDueDate(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                task.getVersion());
    }
}
