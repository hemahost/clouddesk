package com.clouddesk.project;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface ProjectRepository extends JpaRepository<Project, Long> {

    boolean existsByOrganization_IdAndNameKey(Long organizationId, String nameKey);

    boolean existsByOrganization_IdAndNameKeyAndIdNot(
            Long organizationId,
            String nameKey,
            Long projectId);

    @EntityGraph(attributePaths = "team")
    Optional<Project> findByIdAndOrganization_Id(Long projectId, Long organizationId);

    @EntityGraph(attributePaths = "team")
    List<Project> findAllByOrganization_IdOrderByNameAsc(Long organizationId);
}
