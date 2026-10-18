package com.clouddesk.organization;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationInvitationRepository
        extends JpaRepository<OrganizationInvitation, Long> {

    @EntityGraph(attributePaths = {"organization", "invitedBy"})
    List<OrganizationInvitation> findAllByOrganization_IdOrderByCreatedAtDesc(Long organizationId);

    Optional<OrganizationInvitation> findByIdAndOrganization_Id(Long id, Long organizationId);

    boolean existsByOrganization_IdAndEmail(Long organizationId, String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"organization", "invitedBy"})
    @Query("""
            SELECT invitation
            FROM OrganizationInvitation invitation
            WHERE invitation.tokenHash = :tokenHash
            """)
    Optional<OrganizationInvitation> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);
}
