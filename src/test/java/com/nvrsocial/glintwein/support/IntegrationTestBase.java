package com.nvrsocial.glintwein.support;

import com.jayway.jsonpath.JsonPath;
import com.nvrsocial.glintwein.TestcontainersConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTestBase {

    @Autowired
    protected MockMvc mockMvc;

    protected TestUser registerUser(String name) throws Exception {
        String username = name + "_" + UUID.randomUUID().toString().substring(0, 8);
        String email = username + "@test.io";
        String password = "password123";

        String registered = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "%s", "email": "%s", "password": "%s"}
                                """.formatted(username, email, password)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return new TestUser(longValue(registered, "$.id"), username, email, JsonPath.read(login, "$.accessToken"));
    }

    protected Long createWorkspace(TestUser owner) throws Exception {
        return createAndReturnId(post("/api/workspaces"), owner, """
                {"name": "Workspace"}
                """);
    }

    protected void addMember(TestUser actor, Long workspaceId, TestUser user) throws Exception {
        perform(post("/api/workspaces/{workspaceId}/members", workspaceId), actor, """
                {"email": "%s"}
                """.formatted(user.email()))
                .andExpect(status().isCreated());
    }

    protected Long createProject(TestUser actor, Long workspaceId) throws Exception {
        return createAndReturnId(post("/api/workspaces/{workspaceId}/projects", workspaceId), actor, """
                {"name": "Project"}
                """);
    }

    protected Long createTask(TestUser actor, Long workspaceId, Long projectId, String body) throws Exception {
        return createAndReturnId(post("/api/workspaces/{workspaceId}/projects/{projectId}/tasks", workspaceId, projectId), actor, body);
    }

    protected ResultActions perform(MockHttpServletRequestBuilder request, TestUser user) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, user.bearer()));
    }

    protected ResultActions perform(MockHttpServletRequestBuilder request, TestUser user, String body) throws Exception {
        return perform(request.contentType(MediaType.APPLICATION_JSON).content(body), user);
    }

    protected static Long longValue(String json, String path) {
        return ((Number) JsonPath.read(json, path)).longValue();
    }

    private Long createAndReturnId(MockHttpServletRequestBuilder request, TestUser user, String body) throws Exception {
        String response = perform(request, user, body)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return longValue(response, "$.id");
    }

    public record TestUser(Long id, String username, String email, String token) {
        public String bearer() {
            return "Bearer " + token;
        }
    }
}
