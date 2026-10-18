package com.clouddesk.organization;

import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.clouddesk.auth.CloudDeskUserPrincipal;

@RestController
@RequestMapping("/api/invitations")
public class OrganizationInvitationController {

    private final OrganizationInvitationService invitationService;

    public OrganizationInvitationController(OrganizationInvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping("/accept")
    public OrganizationResponse acceptInvitation(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @Valid @RequestBody AcceptOrganizationInvitationRequest request) {
        return invitationService.acceptInvitation(principal.id(), request);
    }
}
