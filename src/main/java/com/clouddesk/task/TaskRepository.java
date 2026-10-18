package com.clouddesk.task;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findAllByProject_IdOrderByCreatedAtDescIdDesc(Long projectId);
}
