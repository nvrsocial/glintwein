package com.nvrsocial.glintwein.task.component;

import com.nvrsocial.glintwein.task.dto.TaskResponse;
import com.nvrsocial.glintwein.task.entity.Task;
import org.springframework.stereotype.Component;

@Component
public class TaskMapper {
    public TaskResponse toResponse(Task task) {
        Long createdById = task.getCreatedBy() == null ? null : task.getCreatedBy().getId();
        String createdByUsername = task.getCreatedBy() == null ? null : task.getCreatedBy().getUsername();
        Long assigneeId = task.getAssignee() == null ? null : task.getAssignee().getId();
        String assigneeUsername = task.getAssignee() == null ? null : task.getAssignee().getUsername();

        return new TaskResponse(task.getId(), task.getProject().getId(), task.getTitle(), task.getDescription(),
                task.getStatus(), task.getPriority(), task.getPosition(), createdById, createdByUsername, assigneeId,
                assigneeUsername, task.getDueDate(), task.getCreatedAt(), task.getUpdatedAt());
    }
}
