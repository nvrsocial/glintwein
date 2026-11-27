package com.nvrsocial.glintwein.task.dto;

import com.nvrsocial.glintwein.task.enums.TaskPriority;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class UpdateTaskRequest {
    @Size(max = 200)
    private String title;

    @Size(max = 5000)
    private String description;

    private TaskPriority priority;

    private LocalDate dueDate;

    private Boolean clearDueDate;

    public UpdateTaskRequest() {}

    public UpdateTaskRequest(String title, String description, TaskPriority priority) {
        this.title = title;
        this.description = description;
        this.priority = priority;
    }

    public UpdateTaskRequest(String title, String description, TaskPriority priority, LocalDate dueDate, Boolean clearDueDate) {
        this(title, description, priority);
        this.dueDate = dueDate;
        this.clearDueDate = clearDueDate;
    }
}
