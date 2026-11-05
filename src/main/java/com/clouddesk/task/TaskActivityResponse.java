package com.clouddesk.task;

import java.time.Instant;

public record TaskActivityResponse(
        Long id,
        Long taskId,
        TaskActivityActorResponse actor,
        TaskActivityType type,
        String description,
        Instant createdAt) {

    static TaskActivityResponse from(TaskActivity activity) {
        return new TaskActivityResponse(
                activity.getId(),
                activity.getTask().getId(),
                TaskActivityActorResponse.from(activity.getActor()),
                activity.getType(),
                activity.getDescription(),
                activity.getCreatedAt());
    }
}
