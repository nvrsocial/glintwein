package com.nvrsocial.glintwein.integration;

import com.nvrsocial.glintwein.support.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccessControlIntegrationTest extends IntegrationTestBase {

    private TestUser alice;
    private Long workspaceId;
    private Long projectId;
    private Long taskId;
    private String projectUrl;
    private String taskUrl;

    @BeforeEach
    void setUp() throws Exception {
        alice = registerUser("alice");
        workspaceId = createWorkspace(alice);
        projectId = createProject(alice, workspaceId);
        taskId = createTask(alice, workspaceId, projectId, """
                {"title": "Secret task"}
                """);
        projectUrl = "/api/workspaces/" + workspaceId + "/projects/" + projectId;
        taskUrl = projectUrl + "/tasks/" + taskId;
    }

    @Test
    void requestsWithoutValidTokenAreUnauthorized() throws Exception {
        mockMvc.perform(get("/api/workspaces")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/me/tasks")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(projectUrl + "/tasks")).andExpect(status().isUnauthorized());
        mockMvc.perform(post(projectUrl + "/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\": \"x\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/workspaces").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonMemberIsForbidden() throws Exception {
        TestUser carol = registerUser("carol");

        perform(get("/api/workspaces/{workspaceId}", workspaceId), carol).andExpect(status().isForbidden());
        perform(get("/api/workspaces/{workspaceId}/projects", workspaceId), carol).andExpect(status().isForbidden());
        perform(get(projectUrl + "/tasks"), carol).andExpect(status().isForbidden());
        perform(get(projectUrl + "/board"), carol).andExpect(status().isForbidden());
        perform(get(taskUrl), carol).andExpect(status().isForbidden());
        perform(post(projectUrl + "/tasks"), carol, "{\"title\": \"Intrusion\"}").andExpect(status().isForbidden());
        perform(patch(taskUrl + "/move"), carol, "{\"status\": \"DONE\"}").andExpect(status().isForbidden());
        perform(post(taskUrl + "/comments"), carol, "{\"content\": \"hi\"}").andExpect(status().isForbidden());
        perform(delete(taskUrl), carol).andExpect(status().isForbidden());
    }

    @Test
    void memberCannotManageProjectsButCanWorkWithTasks() throws Exception {
        TestUser bob = registerUser("bob");
        addMember(alice, workspaceId, bob);

        perform(post("/api/workspaces/{workspaceId}/projects", workspaceId), bob, "{\"name\": \"Bob project\"}")
                .andExpect(status().isForbidden());
        perform(patch(projectUrl), bob, "{\"name\": \"Renamed\"}").andExpect(status().isForbidden());
        perform(delete(projectUrl), bob).andExpect(status().isForbidden());
        perform(delete(taskUrl), bob).andExpect(status().isForbidden());

        perform(post(projectUrl + "/tasks"), bob, "{\"title\": \"Bob task\"}").andExpect(status().isCreated());
        perform(patch(taskUrl + "/move"), bob, "{\"status\": \"IN_PROGRESS\"}").andExpect(status().isOk());
    }

    @Test
    void resourcesOfAnotherWorkspaceAreNotFoundThroughOwnWorkspace() throws Exception {
        TestUser mallory = registerUser("mallory");
        Long ownWorkspaceId = createWorkspace(mallory);
        Long ownProjectId = createProject(mallory, ownWorkspaceId);
        Long ownTaskId = createTask(mallory, ownWorkspaceId, ownProjectId, "{\"title\": \"Own task\"}");
        Long commentId = longValue(perform(post(taskUrl + "/comments"), alice, "{\"content\": \"private\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");

        String foreignProjectUrl = "/api/workspaces/" + ownWorkspaceId + "/projects/" + projectId;
        String foreignTaskUrl = "/api/workspaces/" + ownWorkspaceId + "/projects/" + ownProjectId + "/tasks/" + taskId;
        String ownTaskUrl = "/api/workspaces/" + ownWorkspaceId + "/projects/" + ownProjectId + "/tasks/" + ownTaskId;

        perform(get(foreignProjectUrl), mallory).andExpect(status().isNotFound());
        perform(patch(foreignProjectUrl), mallory, "{\"name\": \"Hijacked\"}").andExpect(status().isNotFound());
        perform(delete(foreignProjectUrl), mallory).andExpect(status().isNotFound());
        perform(get(foreignProjectUrl + "/tasks"), mallory).andExpect(status().isNotFound());
        perform(get(foreignProjectUrl + "/board"), mallory).andExpect(status().isNotFound());
        perform(post(foreignProjectUrl + "/tasks"), mallory, "{\"title\": \"Injected\"}").andExpect(status().isNotFound());

        perform(get(foreignTaskUrl), mallory).andExpect(status().isNotFound());
        perform(patch(foreignTaskUrl), mallory, "{\"title\": \"Hijacked\"}").andExpect(status().isNotFound());
        perform(patch(foreignTaskUrl + "/move"), mallory, "{\"status\": \"DONE\"}").andExpect(status().isNotFound());
        perform(patch(foreignTaskUrl + "/assignee"), mallory, "{\"assigneeId\": %d}".formatted(mallory.id())).andExpect(status().isNotFound());
        perform(delete(foreignTaskUrl), mallory).andExpect(status().isNotFound());
        perform(get(foreignTaskUrl + "/activity"), mallory).andExpect(status().isNotFound());
        perform(get(foreignTaskUrl + "/comments"), mallory).andExpect(status().isNotFound());
        perform(post(foreignTaskUrl + "/comments"), mallory, "{\"content\": \"spam\"}").andExpect(status().isNotFound());

        perform(patch(ownTaskUrl + "/comments/" + commentId), mallory, "{\"content\": \"edited\"}").andExpect(status().isNotFound());
        perform(delete(ownTaskUrl + "/comments/" + commentId), mallory).andExpect(status().isNotFound());
        perform(patch(ownTaskUrl + "/assignee"), mallory, "{\"assigneeId\": %d}".formatted(alice.id())).andExpect(status().isBadRequest());

        perform(get(taskUrl), alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Secret task"))
                .andExpect(jsonPath("$.status").value("TODO"));
        perform(get(taskUrl + "/comments"), alice)
                .andExpect(jsonPath("$[0].content").value("private"));
        perform(get(projectUrl), alice).andExpect(status().isOk());
    }

    @Test
    void invalidRequestBodiesAreRejected() throws Exception {
        perform(post(projectUrl + "/tasks"), alice, "{\"title\": \"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("title")));
        perform(post(projectUrl + "/tasks"), alice, "{\"title\": \"x\", \"status\": \"UNKNOWN\"}").andExpect(status().isBadRequest());
        perform(post(projectUrl + "/tasks"), alice, "{\"title\": \"x\", \"dueDate\": \"2026-13-45\"}").andExpect(status().isBadRequest());
        perform(post(projectUrl + "/tasks"), alice, "{\"title\": ").andExpect(status().isBadRequest());
        perform(patch(taskUrl), alice, "{}").andExpect(status().isBadRequest());
        perform(patch(taskUrl), alice, "{\"dueDate\": \"2030-01-01\", \"clearDueDate\": true}").andExpect(status().isBadRequest());
        perform(patch(taskUrl + "/move"), alice, "{\"status\": \"DONE\", \"position\": -1}").andExpect(status().isBadRequest());
        perform(patch(taskUrl + "/move"), alice, "{}").andExpect(status().isBadRequest());
        perform(post(taskUrl + "/comments"), alice, "{\"content\": \"   \"}").andExpect(status().isBadRequest());
        perform(post("/api/workspaces"), alice, "{\"name\": \"ab\"}").andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"valid_user\", \"email\": \"not-an-email\", \"password\": \"password123\"}"))
                .andExpect(status().isBadRequest());
    }
}
