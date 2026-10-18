package com.clouddesk.organization;

import jakarta.validation.constraints.NotNull;

public record UpdateOrganizationMemberRoleRequest(
        @NotNull MembershipRole role) {
}
