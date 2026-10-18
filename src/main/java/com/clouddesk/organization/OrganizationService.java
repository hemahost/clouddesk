package com.clouddesk.organization;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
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

    @Transactional
    public OrganizationMemberResponse addMember(
            Long callerId,
            Long organizationId,
            AddOrganizationMemberRequest request) {
        OrganizationMembership callerMembership = requireMembership(organizationId, callerId);
        if (callerMembership.getRole() != MembershipRole.OWNER) {
            throw new AccessDeniedException("Only an organization owner can add members");
        }
        if (request.role() == MembershipRole.OWNER) {
            throw new InvalidMembershipRoleException();
        }

        User user = userService.findByEmail(request.email())
                .orElseThrow(OrganizationMemberNotFoundException::new);
        if (membershipRepository.existsByOrganization_IdAndUser_Id(organizationId, user.getId())) {
            throw new DuplicateOrganizationMembershipException();
        }

        try {
            OrganizationMembership membership = membershipRepository.saveAndFlush(
                    new OrganizationMembership(
                            callerMembership.getOrganization(),
                            user,
                            request.role(),
                            Instant.now()));
            return OrganizationMemberResponse.from(membership);
        } catch (DataIntegrityViolationException exception) {
            if (isUniqueViolation(exception)) {
                throw new DuplicateOrganizationMembershipException();
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<OrganizationMemberResponse> getMembers(Long callerId, Long organizationId) {
        requireMembership(organizationId, callerId);
        return membershipRepository.findAllByOrganization_IdOrderByUser_NameAsc(organizationId).stream()
                .map(OrganizationMemberResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public void assertUserCanDeleteAccount(Long userId) {
        if (membershipRepository.existsByUser_IdAndRole(userId, MembershipRole.OWNER)) {
            throw new OrganizationOwnershipException();
        }
    }

    private OrganizationMembership requireMembership(Long organizationId, Long userId) {
        return membershipRepository.findByOrganization_IdAndUser_Id(organizationId, userId)
                .orElseThrow(() -> new AccessDeniedException("Organization membership is required"));
    }

    private boolean isUniqueViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
