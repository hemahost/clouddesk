package com.clouddesk.task;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TaskRepository extends JpaRepository<Task, Long> {

    @EntityGraph(attributePaths = "assignee")
    Optional<Task> findByIdAndProject_IdAndProject_Organization_Id(
            Long taskId,
            Long projectId,
            Long organizationId);

    @EntityGraph(attributePaths = "assignee")
    @Query("""
            SELECT task
            FROM Task task
            WHERE task.project.id = :projectId
              AND (:status IS NULL OR task.status = :status)
              AND (:priority IS NULL OR task.priority = :priority)
              AND (:assigneeUserId IS NULL OR task.assignee.id = :assigneeUserId)
            ORDER BY task.createdAt DESC, task.id DESC
            """)
    Page<Task> findProjectTasks(
            @Param("projectId") Long projectId,
            @Param("status") TaskStatus status,
            @Param("priority") TaskPriority priority,
            @Param("assigneeUserId") Long assigneeUserId,
            Pageable pageable);
}
