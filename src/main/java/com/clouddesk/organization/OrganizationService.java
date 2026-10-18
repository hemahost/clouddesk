package com.clouddesk.organization;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.clouddesk.user.User;
import com.clouddesk.user.UserService;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final UserService userService;

    public OrganizationService(
            OrganizationRepository organizationRepository,
            OrganizationMembershipRepository membershipRepository,
            UserService userService) {
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.userService = userService;
    }

    @Transactional
    public OrganizationResponse createOrganization(Long userId, CreateOrganizationRequest request) {
        User owner = userService.getRequiredUser(userId);
        Instant now = Instant.now();
        Organization organization = organizationRepository.save(
                new Organization(request.name().trim(), now));
        OrganizationMembership membership = membershipRepository.save(
                new OrganizationMembership(organization, owner, MembershipRole.OWNER, now));
        return OrganizationResponse.from(membership);
    }

    @Transactional(readOnly = true)
    public List<OrganizationResponse> getOrganizations(Long userId) {
        return membershipRepository.findAllByUser_IdOrderByOrganization_NameAsc(userId).stream()
                .map(OrganizationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public void assertUserCanDeleteAccount(Long userId) {
        if (membershipRepository.existsByUser_IdAndRole(userId, MembershipRole.OWNER)) {
            throw new OrganizationOwnershipException();
        }
    }
}
