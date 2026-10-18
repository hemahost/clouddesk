package com.clouddesk.organization;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.clouddesk.auth.CloudDeskUserPrincipal;

@RestController
@RequestMapping("/api/organizations")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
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
}
