package com.clouddesk.team;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface TeamRepository extends JpaRepository<Team, Long> {

    boolean existsByOrganization_IdAndNameKey(Long organizationId, String nameKey);

    boolean existsByOrganization_IdAndNameKeyAndIdNot(
            Long organizationId,
            String nameKey,
            Long teamId);

    Optional<Team> findByIdAndOrganization_Id(Long teamId, Long organizationId);

    List<Team> findAllByOrganization_IdOrderByNameAsc(Long organizationId);
}
