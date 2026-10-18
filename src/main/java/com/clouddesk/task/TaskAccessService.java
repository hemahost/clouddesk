package com.clouddesk.task;

import org.springframework.stereotype.Component;

@Component
public class TaskAccessService {

    private final TaskRepository taskRepository;

    public TaskAccessService(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    public Task requireTask(Long organizationId, Long projectId, Long taskId) {
        return taskRepository.findByIdAndProject_IdAndProject_Organization_Id(
                        taskId, projectId, organizationId)
                .orElseThrow(TaskNotFoundException::new);
    }
}
