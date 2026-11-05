package com.clouddesk.task;

import com.clouddesk.user.User;

public record TaskActivityActorResponse(Long id, String name) {

    static TaskActivityActorResponse from(User user) {
        return user == null ? null : new TaskActivityActorResponse(user.getId(), user.getName());
    }
}
