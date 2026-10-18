package com.clouddesk.organization;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransferOrganizationOwnershipRequest(
        @NotNull @Positive Long newOwnerUserId) {
}
