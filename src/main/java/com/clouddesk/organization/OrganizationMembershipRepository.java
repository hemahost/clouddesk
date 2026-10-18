package com.clouddesk.organization;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationMembershipRepository
        extends JpaRepository<OrganizationMembership, Long> {

    @EntityGraph(attributePaths = "organization")
    List<OrganizationMembership> findAllByUser_IdOrderByOrganization_NameAsc(Long userId);

    @EntityGraph(attributePaths = {"organization", "user"})
    Optional<OrganizationMembership> findByOrganization_IdAndUser_Id(Long organizationId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"organization", "user"})
    @Query("""
            SELECT membership
            FROM OrganizationMembership membership
            WHERE membership.organization.id = :organizationId
              AND membership.user.id = :userId
            """)
    Optional<OrganizationMembership> findForUpdate(
            @Param("organizationId") Long organizationId,
            @Param("userId") Long userId);

    @EntityGraph(attributePaths = "user")
    List<OrganizationMembership> findAllByOrganization_IdOrderByUser_NameAsc(Long organizationId);

    boolean existsByOrganization_IdAndUser_Id(Long organizationId, Long userId);

    boolean existsByUser_IdAndRole(Long userId, MembershipRole role);
}
