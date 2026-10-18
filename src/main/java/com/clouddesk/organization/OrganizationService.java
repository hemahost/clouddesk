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
    public OrganizationResponse updateOrganization(
            Long callerId,
            Long organizationId,
            UpdateOrganizationRequest request) {
        OrganizationMembership ownerMembership = requireOwner(organizationId, callerId);
        ownerMembership.getOrganization().updateName(request.name().trim());
        return OrganizationResponse.from(ownerMembership);
    }

    @Transactional
    public void deleteOrganization(Long callerId, Long organizationId) {
        requireOwner(organizationId, callerId);
        organizationRepository.deleteWithMemberships(organizationId);
    }

    @Transactional
    public OrganizationMemberResponse addMember(
            Long callerId,
            Long organizationId,
            AddOrganizationMemberRequest request) {
        OrganizationMembership callerMembership = requireOwner(organizationId, callerId);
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

    @Transactional
    public OrganizationMemberResponse updateMemberRole(
            Long callerId,
            Long organizationId,
            Long memberUserId,
            UpdateOrganizationMemberRoleRequest request) {
        requireOwner(organizationId, callerId);
        if (request.role() == MembershipRole.OWNER) {
            throw new InvalidMembershipRoleException();
        }

        OrganizationMembership membership = getMembership(organizationId, memberUserId);
        rejectOwnerMutation(membership);
        membership.updateRole(request.role());
        return OrganizationMemberResponse.from(membership);
    }

    @Transactional
    public void removeMember(Long callerId, Long organizationId, Long memberUserId) {
        requireOwner(organizationId, callerId);
        OrganizationMembership membership = getMembership(organizationId, memberUserId);
        rejectOwnerMutation(membership);
        membershipRepository.delete(membership);
    }

    @Transactional
    public OwnershipTransferResponse transferOwnership(
            Long callerId,
            Long organizationId,
            TransferOrganizationOwnershipRequest request) {
        OrganizationMembership currentOwner = membershipRepository
                .findForUpdate(organizationId, callerId)
                .orElseThrow(() -> new AccessDeniedException("Organization membership is required"));
        if (currentOwner.getRole() != MembershipRole.OWNER) {
            throw new AccessDeniedException("Organization ownership is required");
        }
        if (callerId.equals(request.newOwnerUserId())) {
            throw new InvalidOwnershipTransferException(
                    "The new owner must be a different organization member");
        }

        OrganizationMembership newOwner = membershipRepository
                .findForUpdate(organizationId, request.newOwnerUserId())
                .orElseThrow(OrganizationMembershipNotFoundException::new);
        if (newOwner.getRole() == MembershipRole.OWNER) {
            throw new InvalidOwnershipTransferException("The selected member is already an owner");
        }

        currentOwner.updateRole(MembershipRole.ADMIN);
        newOwner.updateRole(MembershipRole.OWNER);
        return OwnershipTransferResponse.from(currentOwner, newOwner);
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

    private OrganizationMembership requireOwner(Long organizationId, Long userId) {
        OrganizationMembership membership = requireMembership(organizationId, userId);
        if (membership.getRole() != MembershipRole.OWNER) {
            throw new AccessDeniedException("Organization ownership is required");
        }
        return membership;
    }

    private OrganizationMembership getMembership(Long organizationId, Long userId) {
        return membershipRepository.findByOrganization_IdAndUser_Id(organizationId, userId)
                .orElseThrow(OrganizationMembershipNotFoundException::new);
    }

    private void rejectOwnerMutation(OrganizationMembership membership) {
        if (membership.getRole() == MembershipRole.OWNER) {
            throw new OrganizationOwnerMutationException();
        }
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
