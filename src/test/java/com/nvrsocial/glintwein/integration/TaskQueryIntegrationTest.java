package com.nvrsocial.glintwein.integration;

import com.nvrsocial.glintwein.support.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskQueryIntegrationTest extends IntegrationTestBase {

    private final LocalDate today = LocalDate.now();

    private TestUser alice;
    private TestUser bob;
    private Long workspaceId;
    private String tasksUrl;

    @BeforeEach
    void setUp() throws Exception {
        alice = registerUser("alice");
        bob = registerUser("bob");
        workspaceId = createWorkspace(alice);
        addMember(alice, workspaceId, bob);
        Long projectId = createProject(alice, workspaceId);
        tasksUrl = "/api/workspaces/" + workspaceId + "/projects/" + projectId + "/tasks";

        createTask(alice, workspaceId, projectId, """
                {"title": "Fix login bug", "priority": "HIGH", "assigneeId": %d, "dueDate": "%s"}
                """.formatted(bob.id(), today.minusDays(1)));
        createTask(alice, workspaceId, projectId, """
                {"title": "Write docs", "description": "Describe the LOGIN flow", "priority": "LOW", "dueDate": "%s"}
                """.formatted(today.plusDays(5)));
        createTask(alice, workspaceId, projectId, """
                {"title": "Release 1.0", "status": "DONE", "dueDate": "%s"}
                """.formatted(today.minusDays(1)));
        createTask(alice, workspaceId, projectId, """
                {"title": "Refactor 100%% of services", "status": "IN_REVIEW", "assigneeId": %d}
                """.formatted(bob.id()));
        createTask(alice, workspaceId, projectId, """
                {"title": "Design review", "priority": "HIGH", "status": "IN_PROGRESS", "dueDate": "%s"}
                """.formatted(today.plusDays(10)));
    }

    @Test
    void filtersByStatusPriorityAndAssignee() throws Exception {
        perform(get(tasksUrl).param("status", "TODO"), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", contains("Fix login bug", "Write docs")));

        perform(get(tasksUrl).param("priority", "HIGH"), alice)
                .andExpect(jsonPath("$.content[*].title", contains("Fix login bug", "Design review")));

        perform(get(tasksUrl).param("assigneeId", bob.id().toString()).param("status", "IN_REVIEW"), alice)
                .andExpect(jsonPath("$.content[*].title", contains("Refactor 100% of services")));
    }

    @Test
    void searchesTitleAndDescriptionCaseInsensitively() throws Exception {
        perform(get(tasksUrl).param("q", "LoGiN"), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", containsInAnyOrder("Fix login bug", "Write docs")));

        perform(get(tasksUrl).param("q", "  refac  "), alice)
                .andExpect(jsonPath("$.content[*].title", contains("Refactor 100% of services")));

        perform(get(tasksUrl).param("q", "100%"), alice)
                .andExpect(jsonPath("$.content[*].title", contains("Refactor 100% of services")));

        perform(get(tasksUrl).param("q", "_"), alice)
                .andExpect(jsonPath("$.content", empty()));

        perform(get(tasksUrl).param("q", "' OR '1'='1"), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()));
    }

    @Test
    void filtersByDueDateRange() throws Exception {
        perform(get(tasksUrl).param("dueAfter", today.toString()).param("dueBefore", today.plusDays(7).toString()), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", contains("Write docs")));

        perform(get(tasksUrl).param("dueBefore", today.minusDays(1).toString()), alice)
                .andExpect(jsonPath("$.content[*].title", contains("Fix login bug", "Release 1.0")));

        perform(get(tasksUrl).param("dueAfter", today.plusDays(10).toString()), alice)
                .andExpect(jsonPath("$.content[*].title", contains("Design review")));

        perform(get(tasksUrl).param("dueAfter", today.plusDays(1).toString()).param("dueBefore", today.toString()), alice)
                .andExpect(status().isBadRequest());

        perform(get(tasksUrl).param("dueBefore", "tomorrow"), alice)
                .andExpect(status().isBadRequest());
    }

    @Test
    void overdueExcludesDoneTasksAndTasksWithoutDueDate() throws Exception {
        perform(get(tasksUrl).param("overdue", "true"), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", contains("Fix login bug")));
    }

    @Test
    void paginatesResults() throws Exception {
        perform(get(tasksUrl).param("size", "2").param("page", "0"), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", contains("Fix login bug", "Write docs")))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        perform(get(tasksUrl).param("size", "2").param("page", "2"), alice)
                .andExpect(jsonPath("$.content[*].title", contains("Design review")))
                .andExpect(jsonPath("$.page").value(2));

        perform(get(tasksUrl), alice)
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.content.length()").value(5));

        perform(get(tasksUrl).param("size", "500"), alice)
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void sortsByWhitelistedFields() throws Exception {
        perform(get(tasksUrl).param("sort", "priority,desc"), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].priority", contains("HIGH", "HIGH", "MEDIUM", "MEDIUM", "LOW")));

        perform(get(tasksUrl).param("sort", "priority"), alice)
                .andExpect(jsonPath("$.content[*].priority", contains("LOW", "MEDIUM", "MEDIUM", "HIGH", "HIGH")));

        perform(get(tasksUrl).param("sort", "dueDate"), alice)
                .andExpect(jsonPath("$.content[*].title", contains("Fix login bug", "Release 1.0", "Write docs", "Design review", "Refactor 100% of services")));

        perform(get(tasksUrl).param("sort", "createdAt,desc"), alice)
                .andExpect(jsonPath("$.content[0].title").value("Design review"));
    }

    @Test
    void rejectsUnsupportedSortFields() throws Exception {
        perform(get(tasksUrl).param("sort", "title"), alice)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("title")));

        perform(get(tasksUrl).param("sort", "assignee.password"), alice)
                .andExpect(status().isBadRequest());
    }

    @Test
    void myTasksReturnsTasksAssignedToCurrentUser() throws Exception {
        perform(get("/api/users/me/tasks"), bob)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", contains("Fix login bug", "Refactor 100% of services")))
                .andExpect(jsonPath("$.content[*].assigneeUsername", contains(bob.username(), bob.username())))
                .andExpect(jsonPath("$.totalElements").value(2));

        perform(get("/api/users/me/tasks").param("status", "IN_REVIEW"), bob)
                .andExpect(jsonPath("$.content[*].title", contains("Refactor 100% of services")));

        perform(get("/api/users/me/tasks").param("priority", "HIGH"), bob)
                .andExpect(jsonPath("$.content[*].title", contains("Fix login bug")));

        perform(get("/api/users/me/tasks").param("overdue", "true"), bob)
                .andExpect(jsonPath("$.content[*].title", contains("Fix login bug")));

        perform(get("/api/users/me/tasks").param("q", "REFACTOR"), bob)
                .andExpect(jsonPath("$.content[*].title", contains("Refactor 100% of services")));

        perform(get("/api/users/me/tasks").param("size", "1").param("sort", "priority,desc"), bob)
                .andExpect(jsonPath("$.content[*].title", contains("Fix login bug")))
                .andExpect(jsonPath("$.totalPages").value(2));

        perform(get("/api/users/me/tasks").param("sort", "title"), bob)
                .andExpect(status().isBadRequest());

        perform(get("/api/users/me/tasks"), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void myTasksSpansWorkspacesAndDropsWorkspacesUserLeft() throws Exception {
        Long bobWorkspaceId = createWorkspace(bob);
        Long bobProjectId = createProject(bob, bobWorkspaceId);
        createTask(bob, bobWorkspaceId, bobProjectId, """
                {"title": "Personal task", "assigneeId": %d}
                """.formatted(bob.id()));

        perform(get("/api/users/me/tasks"), bob)
                .andExpect(jsonPath("$.content[*].title", containsInAnyOrder("Fix login bug", "Refactor 100% of services", "Personal task")));

        perform(delete("/api/workspaces/{workspaceId}/members/{userId}", workspaceId, bob.id()), alice)
                .andExpect(status().isNoContent());

        perform(get("/api/users/me/tasks"), bob)
                .andExpect(jsonPath("$.content[*].title", contains("Personal task")))
                .andExpect(jsonPath("$.content[0].createdByUsername").value(bob.username()));
    }
}
