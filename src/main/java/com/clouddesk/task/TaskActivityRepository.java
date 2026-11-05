package com.clouddesk.task;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface TaskActivityRepository extends JpaRepository<TaskActivity, Long> {

    @EntityGraph(attributePaths = "actor")
    Page<TaskActivity> findAllByTask_IdOrderByCreatedAtDescIdDesc(
            Long taskId,
            Pageable pageable);
}
