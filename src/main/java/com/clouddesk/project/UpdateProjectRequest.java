package com.clouddesk.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record UpdateProjectRequest(
        @NotBlank @Size(max = 255) String name,
        @Size(max = 2000) String description,
        @Positive Long teamId) {
}
