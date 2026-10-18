package com.clouddesk.organization;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.clouddesk.auth.CloudDeskUserPrincipal;

@RestController
@RequestMapping("/api/organizations")
public class OrganizationController {

    private final OrganizationService organizationService;
    private final OrganizationInvitationService invitationService;

    public OrganizationController(
            OrganizationService organizationService,
            OrganizationInvitationService invitationService) {
        this.organizationService = organizationService;
        this.invitationService = invitationService;
    }

    @PostMapping
    public ResponseEntity<OrganizationResponse> createOrganization(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @Valid @RequestBody CreateOrganizationRequest request) {
        OrganizationResponse created = organizationService.createOrganization(principal.id(), request);
        return ResponseEntity
                .created(URI.create("/api/organizations/" + created.id()))
                .body(created);
    }

    @GetMapping
    public List<OrganizationResponse> getOrganizations(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal) {
        return organizationService.getOrganizations(principal.id());
    }

    @PatchMapping("/{organizationId}")
    public OrganizationResponse updateOrganization(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @Valid @RequestBody UpdateOrganizationRequest request) {
        return organizationService.updateOrganization(principal.id(), organizationId, request);
    }

    @DeleteMapping("/{organizationId}")
    public ResponseEntity<Void> deleteOrganization(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId) {
        organizationService.deleteOrganization(principal.id(), organizationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{organizationId}/members")
    public ResponseEntity<OrganizationMemberResponse> addMember(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @Valid @RequestBody AddOrganizationMemberRequest request) {
        OrganizationMemberResponse created = organizationService.addMember(
                principal.id(), organizationId, request);
        return ResponseEntity
                .created(URI.create("/api/organizations/%d/members/%d"
                        .formatted(organizationId, created.userId())))
                .body(created);
    }

    @GetMapping("/{organizationId}/members")
    public List<OrganizationMemberResponse> getMembers(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId) {
        return organizationService.getMembers(principal.id(), organizationId);
    }

    @PatchMapping("/{organizationId}/members/{memberUserId}")
    public OrganizationMemberResponse updateMemberRole(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long memberUserId,
            @Valid @RequestBody UpdateOrganizationMemberRoleRequest request) {
        return organizationService.updateMemberRole(
                principal.id(), organizationId, memberUserId, request);
    }

    @DeleteMapping("/{organizationId}/members/{memberUserId}")
    public ResponseEntity<Void> removeMember(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long memberUserId) {
        organizationService.removeMember(principal.id(), organizationId, memberUserId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{organizationId}/ownership-transfer")
    public OwnershipTransferResponse transferOwnership(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @Valid @RequestBody TransferOrganizationOwnershipRequest request) {
        return organizationService.transferOwnership(principal.id(), organizationId, request);
    }

    @PostMapping("/{organizationId}/invitations")
    public ResponseEntity<CreatedOrganizationInvitationResponse> createInvitation(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @Valid @RequestBody CreateOrganizationInvitationRequest request) {
        CreatedOrganizationInvitationResponse created = invitationService.createInvitation(
                principal.id(), organizationId, request);
        return ResponseEntity
                .created(URI.create("/api/organizations/%d/invitations/%d"
                        .formatted(organizationId, created.invitation().id())))
                .body(created);
    }

    @GetMapping("/{organizationId}/invitations")
    public List<OrganizationInvitationResponse> getInvitations(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId) {
        return invitationService.getInvitations(principal.id(), organizationId);
    }

    @DeleteMapping("/{organizationId}/invitations/{invitationId}")
    public ResponseEntity<Void> revokeInvitation(
            @AuthenticationPrincipal CloudDeskUserPrincipal principal,
            @PathVariable Long organizationId,
            @PathVariable Long invitationId) {
        invitationService.revokeInvitation(principal.id(), organizationId, invitationId);
        return ResponseEntity.noContent().build();
    }
}
