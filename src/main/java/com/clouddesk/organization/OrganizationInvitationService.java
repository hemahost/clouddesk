package com.clouddesk.organization;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.clouddesk.user.User;
import com.clouddesk.user.UserService;

@Service
public class OrganizationInvitationService {

    private static final Duration INVITATION_LIFETIME = Duration.ofDays(7);

    private final OrganizationInvitationRepository invitationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final OrganizationAccessService organizationAccessService;
    private final InvitationTokenService tokenService;
    private final UserService userService;

    public OrganizationInvitationService(
            OrganizationInvitationRepository invitationRepository,
            OrganizationMembershipRepository membershipRepository,
            OrganizationAccessService organizationAccessService,
            InvitationTokenService tokenService,
            UserService userService) {
        this.invitationRepository = invitationRepository;
        this.membershipRepository = membershipRepository;
        this.organizationAccessService = organizationAccessService;
        this.tokenService = tokenService;
        this.userService = userService;
    }

    @Transactional
    public CreatedOrganizationInvitationResponse createInvitation(
            Long callerId,
            Long organizationId,
            CreateOrganizationInvitationRequest request) {
        OrganizationMembership ownerMembership = organizationAccessService.requireOwner(
                organizationId, callerId);
        if (request.role() == MembershipRole.OWNER) {
            throw new InvalidMembershipRoleException();
        }

        String email = normalizeEmail(request.email());
        userService.findByEmail(email).ifPresent(user -> {
            if (membershipRepository.existsByOrganization_IdAndUser_Id(organizationId, user.getId())) {
                throw new DuplicateOrganizationMembershipException();
            }
        });
        if (invitationRepository.existsByOrganization_IdAndEmail(organizationId, email)) {
            throw new DuplicateOrganizationInvitationException();
        }

        String token = tokenService.generate();
        Instant createdAt = Instant.now();
        OrganizationInvitation invitation = new OrganizationInvitation(
                ownerMembership.getOrganization(),
                ownerMembership.getUser(),
                email,
                request.role(),
                tokenService.hash(token),
                createdAt,
                createdAt.plus(INVITATION_LIFETIME));

        try {
            return CreatedOrganizationInvitationResponse.from(
                    invitationRepository.saveAndFlush(invitation),
                    token);
        } catch (DataIntegrityViolationException exception) {
            if (isUniqueViolation(exception)) {
                throw new DuplicateOrganizationInvitationException();
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<OrganizationInvitationResponse> getInvitations(Long callerId, Long organizationId) {
        organizationAccessService.requireOwner(organizationId, callerId);
        return invitationRepository.findAllByOrganization_IdOrderByCreatedAtDesc(organizationId).stream()
                .map(OrganizationInvitationResponse::from)
                .toList();
    }

    @Transactional
    public void revokeInvitation(Long callerId, Long organizationId, Long invitationId) {
        organizationAccessService.requireOwner(organizationId, callerId);
        OrganizationInvitation invitation = invitationRepository
                .findByIdAndOrganization_Id(invitationId, organizationId)
                .orElseThrow(OrganizationInvitationNotFoundException::new);
        invitationRepository.delete(invitation);
    }

    @Transactional
    public OrganizationResponse acceptInvitation(
            Long callerId,
            AcceptOrganizationInvitationRequest request) {
        OrganizationInvitation invitation = invitationRepository
                .findByTokenHashForUpdate(tokenService.hash(request.token().trim()))
                .orElseThrow(OrganizationInvitationNotFoundException::new);
        if (!invitation.getExpiresAt().isAfter(Instant.now())) {
            throw new OrganizationInvitationExpiredException();
        }

        User user = userService.getRequiredUser(callerId);
        if (!invitation.getEmail().equals(user.getEmail())) {
            throw new AccessDeniedException("Invitation email does not match the authenticated user");
        }
        if (membershipRepository.existsByOrganization_IdAndUser_Id(
                invitation.getOrganization().getId(), callerId)) {
            throw new DuplicateOrganizationMembershipException();
        }

        OrganizationMembership membership;
        try {
            membership = membershipRepository.saveAndFlush(
                    new OrganizationMembership(
                            invitation.getOrganization(),
                            user,
                            invitation.getRole(),
                            Instant.now()));
        } catch (DataIntegrityViolationException exception) {
            if (isUniqueViolation(exception)) {
                throw new DuplicateOrganizationMembershipException();
            }
            throw exception;
        }
        invitationRepository.delete(invitation);
        return OrganizationResponse.from(membership);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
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
