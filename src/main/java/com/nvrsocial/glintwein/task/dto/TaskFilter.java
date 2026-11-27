package com.nvrsocial.glintwein.task.dto;

import com.nvrsocial.glintwein.task.enums.TaskPriority;
import com.nvrsocial.glintwein.task.enums.TaskStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter

public class TaskFilter {
    private TaskStatus status;
    private TaskPriority priority;
    private Long assigneeId;
    private String q;
    private LocalDate dueBefore;
    private LocalDate dueAfter;
    private Boolean overdue;

    public TaskFilter() {}

    public TaskFilter(TaskStatus status, TaskPriority priority, Long assigneeId, String q, LocalDate dueBefore,
                      LocalDate dueAfter, Boolean overdue) {
        this.status = status;
        this.priority = priority;
        this.assigneeId = assigneeId;
        this.q = q;
        this.dueBefore = dueBefore;
        this.dueAfter = dueAfter;
        this.overdue = overdue;
    }
}
