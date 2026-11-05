package com.clouddesk.task;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    @EntityGraph(attributePaths = "author")
    Page<TaskComment> findAllByTask_IdOrderByCreatedAtAscIdAsc(
            Long taskId,
            Pageable pageable);

    @EntityGraph(attributePaths = "author")
    Optional<TaskComment> findByIdAndTask_IdAndTask_Project_IdAndTask_Project_Organization_Id(
            Long commentId,
            Long taskId,
            Long projectId,
            Long organizationId);
}
