package com.clouddesk.organization;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationMembershipRepository
        extends JpaRepository<OrganizationMembership, Long> {

    @EntityGraph(attributePaths = "organization")
    List<OrganizationMembership> findAllByUser_IdOrderByOrganization_NameAsc(Long userId);

    boolean existsByUser_IdAndRole(Long userId, MembershipRole role);
}
