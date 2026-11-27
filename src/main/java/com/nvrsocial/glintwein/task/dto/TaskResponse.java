package com.nvrsocial.glintwein.task.dto;

import com.nvrsocial.glintwein.task.enums.TaskPriority;
import com.nvrsocial.glintwein.task.enums.TaskStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter

public class TaskResponse {
    private Long id;
    private Long projectId;
    private String title;
    private String description;
    private TaskStatus status;
    private TaskPriority priority;
    private Integer position;
    private Long createdById;
    private String createdByUsername;
    private Long assigneeId;
    private String assigneeUsername;
    private LocalDate dueDate;
    private Instant createdAt;
    private Instant updatedAt;

    public TaskResponse(Long id, Long projectId, String title, String description, TaskStatus status, TaskPriority priority,
                        Integer position, Long createdById, String createdByUsername, Long assigneeId, String assigneeUsername,
                        LocalDate dueDate, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.projectId = projectId;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.position = position;
        this.createdById = createdById;
        this.createdByUsername = createdByUsername;
        this.assigneeId = assigneeId;
        this.assigneeUsername = assigneeUsername;
        this.dueDate = dueDate;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
