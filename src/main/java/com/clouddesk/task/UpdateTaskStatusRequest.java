package com.clouddesk.task;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record UpdateTaskStatusRequest(
        @NotNull TaskStatus status,
        @NotNull @PositiveOrZero Long version) {
}
