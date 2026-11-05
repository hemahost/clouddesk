package com.clouddesk.task;

import org.springframework.data.domain.PageRequest;

final class TaskPagination {

    private static final int MAX_PAGE_SIZE = 100;

    private TaskPagination() {
    }

    static PageRequest pageRequest(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidTaskPageException();
        }
        return PageRequest.of(page, size);
    }
}
