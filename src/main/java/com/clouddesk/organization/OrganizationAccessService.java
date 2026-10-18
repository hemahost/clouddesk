package com.clouddesk.organization;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
class OrganizationAccessService {

    private final OrganizationMembershipRepository membershipRepository;

    OrganizationAccessService(OrganizationMembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;
    }

    OrganizationMembership requireMember(Long organizationId, Long userId) {
        return membershipRepository.findByOrganization_IdAndUser_Id(organizationId, userId)
                .orElseThrow(() -> new AccessDeniedException("Organization membership is required"));
    }

    OrganizationMembership requireOwner(Long organizationId, Long userId) {
        OrganizationMembership membership = requireMember(organizationId, userId);
        if (membership.getRole() != MembershipRole.OWNER) {
            throw new AccessDeniedException("Organization ownership is required");
        }
        return membership;
    }

    OrganizationMembership getMembership(Long organizationId, Long userId) {
        return membershipRepository.findByOrganization_IdAndUser_Id(organizationId, userId)
                .orElseThrow(OrganizationMembershipNotFoundException::new);
    }
}
