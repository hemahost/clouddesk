package com.clouddesk.organization;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AcceptOrganizationInvitationRequest(
        @NotBlank @Size(max = 200) String token) {

    @Override
    public String toString() {
        return "AcceptOrganizationInvitationRequest[token=[REDACTED]]";
    }
}
