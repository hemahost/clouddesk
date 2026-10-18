package com.clouddesk.task;

import com.clouddesk.user.User;

public record TaskAssigneeResponse(Long id, String name, String email) {

    static TaskAssigneeResponse from(User user) {
        return user == null ? null : new TaskAssigneeResponse(
                user.getId(), user.getName(), user.getEmail());
    }
}
