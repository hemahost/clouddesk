package com.clouddesk.team;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface TeamRepository extends JpaRepository<Team, Long> {

    boolean existsByOrganization_IdAndNameKey(Long organizationId, String nameKey);

    List<Team> findAllByOrganization_IdOrderByNameAsc(Long organizationId);
}
