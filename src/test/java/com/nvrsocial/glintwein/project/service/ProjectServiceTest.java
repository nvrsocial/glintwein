package com.nvrsocial.glintwein.project.service;

import com.nvrsocial.glintwein.common.exception.WorkspaceAccessDeniedException;
import com.nvrsocial.glintwein.project.component.ProjectMapper;
import com.nvrsocial.glintwein.project.dto.ProjectRequest;
import com.nvrsocial.glintwein.project.dto.ProjectResponse;
import com.nvrsocial.glintwein.project.dto.UpdateProjectRequest;
import com.nvrsocial.glintwein.project.entity.Project;
import com.nvrsocial.glintwein.project.repository.ProjectRepository;
import com.nvrsocial.glintwein.user.entity.User;
import com.nvrsocial.glintwein.workspace.entity.Workspace;
import com.nvrsocial.glintwein.workspace.enums.WorkspaceRole;
import com.nvrsocial.glintwein.workspace.repository.WorkspaceMemberRepository;
import com.nvrsocial.glintwein.workspace.repository.WorkspaceRepository;
import com.nvrsocial.glintwein.workspace.service.WorkspaceAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static com.nvrsocial.glintwein.support.TestEntities.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {
    private static final Long WORKSPACE_ID = 1L;
    private static final Long PROJECT_ID = 5L;
    private static final Long USER_ID = 10L;

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private WorkspaceRepository workspaceRepository;
    @Mock
    private WorkspaceMemberRepository workspaceMemberRepository;

    private ProjectService projectService;
    private Workspace workspace;
    private User user;

    @BeforeEach
    void setUp() {
        projectService = new ProjectService(projectRepository, workspaceRepository,
                new WorkspaceAccessService(workspaceMemberRepository), new ProjectMapper());
        workspace = workspace(WORKSPACE_ID);
        user = user(USER_ID);
    }

    private void givenRole(WorkspaceRole role) {
        when(workspaceMemberRepository.findByWorkspaceIdAndUserId(WORKSPACE_ID, USER_ID))
                .thenReturn(Optional.of(member(user, workspace, role)));
    }

    @Test
    void memberCannotCreateProject() {
        when(workspaceRepository.findById(WORKSPACE_ID)).thenReturn(Optional.of(workspace));
        givenRole(WorkspaceRole.MEMBER);

        assertThatThrownBy(() -> projectService.createProject(WORKSPACE_ID, USER_ID, new ProjectRequest("Roadmap", null)))
                .isInstanceOf(WorkspaceAccessDeniedException.class);

        verify(projectRepository, never()).save(any());
    }

    @Test
    void memberCannotUpdateProject() {
        givenRole(WorkspaceRole.MEMBER);

        assertThatThrownBy(() -> projectService.updateProject(WORKSPACE_ID, PROJECT_ID, USER_ID, new UpdateProjectRequest("Renamed", null)))
                .isInstanceOf(WorkspaceAccessDeniedException.class);

        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void memberCannotDeleteProject() {
        givenRole(WorkspaceRole.MEMBER);

        assertThatThrownBy(() -> projectService.deleteProject(WORKSPACE_ID, PROJECT_ID, USER_ID))
                .isInstanceOf(WorkspaceAccessDeniedException.class);

        verify(projectRepository, never()).delete(any());
    }

    @Test
    void nonMemberCannotListProjects() {
        when(workspaceMemberRepository.findByWorkspaceIdAndUserId(WORKSPACE_ID, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.getProjects(WORKSPACE_ID, USER_ID))
                .isInstanceOf(WorkspaceAccessDeniedException.class);

        verify(projectRepository, never()).findByWorkspaceIdOrderByCreatedAtAsc(any());
    }

    @Test
    void adminCanCreateProject() {
        when(workspaceRepository.findById(WORKSPACE_ID)).thenReturn(Optional.of(workspace));
        givenRole(WorkspaceRole.ADMIN);
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> {
            Project project = invocation.getArgument(0);
            project.setId(PROJECT_ID);
            return project;
        });

        ProjectResponse response = projectService.createProject(WORKSPACE_ID, USER_ID, new ProjectRequest("  Roadmap  ", null));

        assertThat(response.getId()).isEqualTo(PROJECT_ID);
        assertThat(response.getName()).isEqualTo("Roadmap");
        assertThat(response.getWorkspaceId()).isEqualTo(WORKSPACE_ID);
    }

    @Test
    void ownerCanDeleteProject() {
        givenRole(WorkspaceRole.OWNER);
        Project project = project(PROJECT_ID, workspace);
        when(projectRepository.findByIdAndWorkspaceId(PROJECT_ID, WORKSPACE_ID)).thenReturn(Optional.of(project));

        projectService.deleteProject(WORKSPACE_ID, PROJECT_ID, USER_ID);

        verify(projectRepository).delete(project);
    }
}
