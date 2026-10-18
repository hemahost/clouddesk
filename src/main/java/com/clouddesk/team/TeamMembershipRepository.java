package com.clouddesk.team;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface TeamMembershipRepository extends JpaRepository<TeamMembership, Long> {

    boolean existsByTeam_IdAndOrganizationMembership_Id(
            Long teamId,
            Long organizationMembershipId);

    @EntityGraph(attributePaths = "organizationMembership.user")
    List<TeamMembership> findAllByTeam_IdOrderByOrganizationMembership_User_NameAsc(Long teamId);

    Optional<TeamMembership> findByTeam_IdAndOrganizationMembership_User_Id(
            Long teamId,
            Long userId);
}
