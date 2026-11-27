package com.nvrsocial.glintwein.task.controller;

import com.nvrsocial.glintwein.common.dto.PageResponse;
import com.nvrsocial.glintwein.task.dto.TaskFilter;
import com.nvrsocial.glintwein.task.dto.TaskResponse;
import com.nvrsocial.glintwein.task.enums.TaskPriority;
import com.nvrsocial.glintwein.task.enums.TaskStatus;
import com.nvrsocial.glintwein.task.service.TaskService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me/tasks")
public class MyTaskController {

    private final TaskService taskService;

    public MyTaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<TaskResponse>> getMyTasks(@RequestParam(required = false) TaskStatus status,
                                                                 @RequestParam(required = false) TaskPriority priority,
                                                                 @RequestParam(required = false) String q,
                                                                 @RequestParam(required = false) Boolean overdue,
                                                                 @PageableDefault(size = 20) Pageable pageable,
                                                                 @AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());

        TaskFilter filter = new TaskFilter(status, priority, null, q, null, null, overdue);

        return ResponseEntity.ok(taskService.getMyTasks(userId, filter, pageable));
    }
}
