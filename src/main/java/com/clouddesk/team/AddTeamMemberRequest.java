package com.clouddesk.team;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AddTeamMemberRequest(
        @NotNull @Positive Long userId) {
}
