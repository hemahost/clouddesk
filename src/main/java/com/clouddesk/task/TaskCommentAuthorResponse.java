package com.clouddesk.task;

import com.clouddesk.user.User;

public record TaskCommentAuthorResponse(Long id, String name) {

    static TaskCommentAuthorResponse from(User user) {
        return user == null ? null : new TaskCommentAuthorResponse(user.getId(), user.getName());
    }
}
