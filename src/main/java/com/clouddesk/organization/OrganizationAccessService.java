package com.clouddesk.organization;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
public class OrganizationAccessService {

    private final OrganizationMembershipRepository membershipRepository;

    public OrganizationAccessService(OrganizationMembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;
    }

    public OrganizationMembership requireMember(Long organizationId, Long userId) {
        return membershipRepository.findByOrganization_IdAndUser_Id(organizationId, userId)
                .orElseThrow(() -> new AccessDeniedException("Organization membership is required"));
    }

    public OrganizationMembership requireManager(Long organizationId, Long userId) {
        OrganizationMembership membership = requireMember(organizationId, userId);
        if (membership.getRole() == MembershipRole.MEMBER) {
            throw new AccessDeniedException("Organization management permission is required");
        }
        return membership;
    }

    public OrganizationMembership requireOwner(Long organizationId, Long userId) {
        OrganizationMembership membership = requireMember(organizationId, userId);
        if (membership.getRole() != MembershipRole.OWNER) {
            throw new AccessDeniedException("Organization ownership is required");
        }
        return membership;
    }

    public OrganizationMembership getMembership(Long organizationId, Long userId) {
        return membershipRepository.findByOrganization_IdAndUser_Id(organizationId, userId)
                .orElseThrow(OrganizationMembershipNotFoundException::new);
    }
}
