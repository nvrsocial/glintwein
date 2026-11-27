package com.nvrsocial.glintwein.integration;

import com.nvrsocial.glintwein.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WorkflowIntegrationTest extends IntegrationTestBase {

    @Test
    void teamCollaboratesOnTaskAndAssigneeIsNotified() throws Exception {
        TestUser alice = registerUser("alice");
        TestUser bob = registerUser("bob");

        Long workspaceId = createWorkspace(alice);
        addMember(alice, workspaceId, bob);
        Long projectId = createProject(alice, workspaceId);
        Long taskId = createTask(alice, workspaceId, projectId, """
                {"title": "Prepare release", "priority": "HIGH", "dueDate": "2030-01-15"}
                """);
        String taskUrl = "/api/workspaces/" + workspaceId + "/projects/" + projectId + "/tasks/" + taskId;

        perform(patch(taskUrl + "/assignee"), alice, """
                {"assigneeId": %d}
                """.formatted(bob.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(bob.id()))
                .andExpect(jsonPath("$.assigneeUsername").value(bob.username()))
                .andExpect(jsonPath("$.createdById").value(alice.id()))
                .andExpect(jsonPath("$.createdByUsername").value(alice.username()))
                .andExpect(jsonPath("$.dueDate").value("2030-01-15"));

        perform(patch(taskUrl + "/move"), alice, """
                {"status": "IN_REVIEW", "position": 0}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.position").value(0));

        perform(post(taskUrl + "/comments"), alice, """
                {"content": "Ready for review"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorUsername").value(alice.username()));

        perform(get("/api/notifications"), bob)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].type", contains("TASK_COMMENTED", "TASK_STATUS_CHANGED", "TASK_ASSIGNED", "WORKSPACE_MEMBER_ADDED")))
                .andExpect(jsonPath("$[0].taskId").value(taskId))
                .andExpect(jsonPath("$[0].actorId").value(alice.id()))
                .andExpect(jsonPath("$[0].read").value(false));

        perform(get("/api/notifications/unread-count"), bob)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(4));

        perform(get("/api/notifications"), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));

        perform(post(taskUrl + "/comments"), bob, """
                {"content": "Looks good"}
                """)
                .andExpect(status().isCreated());

        perform(get("/api/notifications"), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].type", contains("TASK_COMMENTED")));

        perform(get("/api/workspaces/{workspaceId}/projects/{projectId}/board", workspaceId, projectId), bob)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.columns[*].status", contains("TODO", "IN_PROGRESS", "IN_REVIEW", "DONE")))
                .andExpect(jsonPath("$.columns[2].tasks[0].id").value(taskId))
                .andExpect(jsonPath("$.columns[2].tasks[0].assigneeUsername").value(bob.username()));

        perform(get(taskUrl + "/activity"), bob)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].type", contains("CREATED", "ASSIGNEE_CHANGED", "STATUS_CHANGED", "COMMENT_ADDED", "COMMENT_ADDED")));

        perform(get("/api/users/me/tasks"), bob)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(taskId));

        perform(patch("/api/notifications/read-all"), bob)
                .andExpect(status().isNoContent());

        perform(get("/api/notifications/unread-count"), bob)
                .andExpect(jsonPath("$.count").value(0));
    }
}
