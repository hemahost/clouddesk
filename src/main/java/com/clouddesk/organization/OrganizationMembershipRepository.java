package com.clouddesk.organization;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationMembershipRepository
        extends JpaRepository<OrganizationMembership, Long> {

    @EntityGraph(attributePaths = "organization")
    List<OrganizationMembership> findAllByUser_IdOrderByOrganization_NameAsc(Long userId);

    @EntityGraph(attributePaths = {"organization", "user"})
    Optional<OrganizationMembership> findByOrganization_IdAndUser_Id(Long organizationId, Long userId);

    @EntityGraph(attributePaths = "user")
    List<OrganizationMembership> findAllByOrganization_IdOrderByUser_NameAsc(Long organizationId);

    boolean existsByOrganization_IdAndUser_Id(Long organizationId, Long userId);

    boolean existsByUser_IdAndRole(Long userId, MembershipRole role);
}
