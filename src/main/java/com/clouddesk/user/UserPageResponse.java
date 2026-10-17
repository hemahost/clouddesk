package com.clouddesk.user;

import java.util.List;

import org.springframework.data.domain.Page;

public record UserPageResponse(
        List<UserResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {

    static UserPageResponse from(Page<User> users) {
        return new UserPageResponse(
                users.getContent().stream().map(UserResponse::from).toList(),
                users.getNumber(),
                users.getSize(),
                users.getTotalElements(),
                users.getTotalPages(),
                users.isFirst(),
                users.isLast());
    }
}
