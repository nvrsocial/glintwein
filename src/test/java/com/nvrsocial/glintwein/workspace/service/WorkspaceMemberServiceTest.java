package com.nvrsocial.glintwein.workspace.service;

import com.nvrsocial.glintwein.common.exception.WorkspaceAccessDeniedException;
import com.nvrsocial.glintwein.notification.service.NotificationService;
import com.nvrsocial.glintwein.task.service.TaskService;
import com.nvrsocial.glintwein.user.entity.User;
import com.nvrsocial.glintwein.user.repository.UserRepository;
import com.nvrsocial.glintwein.workspace.component.WorkspaceMemberMapper;
import com.nvrsocial.glintwein.workspace.dto.UpdateWorkspaceMemberRoleRequest;
import com.nvrsocial.glintwein.workspace.dto.WorkspaceMemberResponse;
import com.nvrsocial.glintwein.workspace.entity.Workspace;
import com.nvrsocial.glintwein.workspace.entity.WorkspaceMember;
import com.nvrsocial.glintwein.workspace.enums.WorkspaceRole;
import com.nvrsocial.glintwein.workspace.repository.WorkspaceMemberRepository;
import com.nvrsocial.glintwein.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static com.nvrsocial.glintwein.support.TestEntities.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkspaceMemberServiceTest {
    private static final Long WORKSPACE_ID = 1L;
    private static final Long CURRENT_USER_ID = 10L;
    private static final Long TARGET_USER_ID = 20L;

    @Mock
    private WorkspaceMemberRepository workspaceMemberRepository;
    @Mock
    private WorkspaceRepository workspaceRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private TaskService taskService;
    @Mock
    private NotificationService notificationService;

    private WorkspaceMemberService workspaceMemberService;
    private Workspace workspace;
    private User currentUser;
    private User targetUser;

    @BeforeEach
    void setUp() {
        workspaceMemberService = new WorkspaceMemberService(workspaceMemberRepository, new WorkspaceMemberMapper(), workspaceRepository,
                userRepository, new WorkspaceAccessService(workspaceMemberRepository), taskService, notificationService);
        workspace = workspace(WORKSPACE_ID);
        currentUser = user(CURRENT_USER_ID);
        targetUser = user(TARGET_USER_ID);
    }

    private WorkspaceMember givenMember(User user, WorkspaceRole role) {
        WorkspaceMember member = member(user, workspace, role);
        when(workspaceMemberRepository.findByWorkspaceIdAndUserId(WORKSPACE_ID, user.getId())).thenReturn(Optional.of(member));
        return member;
    }

    @ParameterizedTest
    @EnumSource(value = WorkspaceRole.class, names = {"ADMIN", "OWNER"})
    void adminCannotRemoveAdminOrOwner(WorkspaceRole targetRole) {
        when(workspaceRepository.existsById(WORKSPACE_ID)).thenReturn(true);
        givenMember(currentUser, WorkspaceRole.ADMIN);
        givenMember(targetUser, targetRole);

        assertThatThrownBy(() -> workspaceMemberService.removeMember(WORKSPACE_ID, CURRENT_USER_ID, TARGET_USER_ID))
                .isInstanceOf(WorkspaceAccessDeniedException.class);

        verify(workspaceMemberRepository, never()).delete(any());
        verify(taskService, never()).unassignMemberTasks(anyLong(), anyLong(), any());
    }

    @Test
    void adminCanRemoveMember() {
        when(workspaceRepository.existsById(WORKSPACE_ID)).thenReturn(true);
        givenMember(currentUser, WorkspaceRole.ADMIN);
        WorkspaceMember target = givenMember(targetUser, WorkspaceRole.MEMBER);

        workspaceMemberService.removeMember(WORKSPACE_ID, CURRENT_USER_ID, TARGET_USER_ID);

        verify(taskService).unassignMemberTasks(WORKSPACE_ID, TARGET_USER_ID, currentUser);
        verify(notificationService).deleteWorkspaceNotifications(WORKSPACE_ID, TARGET_USER_ID);
        verify(workspaceMemberRepository).delete(target);
    }

    @Test
    void ownerCanRemoveAdmin() {
        when(workspaceRepository.existsById(WORKSPACE_ID)).thenReturn(true);
        givenMember(currentUser, WorkspaceRole.OWNER);
        WorkspaceMember target = givenMember(targetUser, WorkspaceRole.ADMIN);

        workspaceMemberService.removeMember(WORKSPACE_ID, CURRENT_USER_ID, TARGET_USER_ID);

        verify(workspaceMemberRepository).delete(target);
    }

    @Test
    void ownerCannotGrantOwnerRole() {
        when(workspaceRepository.existsById(WORKSPACE_ID)).thenReturn(true);
        givenMember(currentUser, WorkspaceRole.OWNER);
        WorkspaceMember target = givenMember(targetUser, WorkspaceRole.MEMBER);

        assertThatThrownBy(() -> workspaceMemberService.updateMemberRole(WORKSPACE_ID, CURRENT_USER_ID, TARGET_USER_ID,
                new UpdateWorkspaceMemberRoleRequest(WorkspaceRole.OWNER)))
                .isInstanceOf(WorkspaceAccessDeniedException.class);

        assertThat(target.getRole()).isEqualTo(WorkspaceRole.MEMBER);
    }

    @Test
    void ownerCannotChangeOwnRole() {
        when(workspaceRepository.existsById(WORKSPACE_ID)).thenReturn(true);
        WorkspaceMember self = givenMember(currentUser, WorkspaceRole.OWNER);

        assertThatThrownBy(() -> workspaceMemberService.updateMemberRole(WORKSPACE_ID, CURRENT_USER_ID, CURRENT_USER_ID,
                new UpdateWorkspaceMemberRoleRequest(WorkspaceRole.ADMIN)))
                .isInstanceOf(WorkspaceAccessDeniedException.class);

        assertThat(self.getRole()).isEqualTo(WorkspaceRole.OWNER);
    }

    @Test
    void adminCannotChangeRoles() {
        when(workspaceRepository.existsById(WORKSPACE_ID)).thenReturn(true);
        givenMember(currentUser, WorkspaceRole.ADMIN);

        assertThatThrownBy(() -> workspaceMemberService.updateMemberRole(WORKSPACE_ID, CURRENT_USER_ID, TARGET_USER_ID,
                new UpdateWorkspaceMemberRoleRequest(WorkspaceRole.ADMIN)))
                .isInstanceOf(WorkspaceAccessDeniedException.class);
    }

    @Test
    void ownerCanPromoteMemberToAdmin() {
        when(workspaceRepository.existsById(WORKSPACE_ID)).thenReturn(true);
        givenMember(currentUser, WorkspaceRole.OWNER);
        WorkspaceMember target = givenMember(targetUser, WorkspaceRole.MEMBER);

        WorkspaceMemberResponse response = workspaceMemberService.updateMemberRole(WORKSPACE_ID, CURRENT_USER_ID, TARGET_USER_ID,
                new UpdateWorkspaceMemberRoleRequest(WorkspaceRole.ADMIN));

        assertThat(target.getRole()).isEqualTo(WorkspaceRole.ADMIN);
        assertThat(response.getRole()).isEqualTo(WorkspaceRole.ADMIN);
    }
}
