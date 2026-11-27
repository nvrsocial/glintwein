package com.nvrsocial.glintwein.comment.service;

import com.nvrsocial.glintwein.activity.service.TaskActivityService;
import com.nvrsocial.glintwein.comment.component.CommentMapper;
import com.nvrsocial.glintwein.comment.dto.CommentRequest;
import com.nvrsocial.glintwein.comment.dto.CommentResponse;
import com.nvrsocial.glintwein.comment.entity.TaskComment;
import com.nvrsocial.glintwein.comment.repository.TaskCommentRepository;
import com.nvrsocial.glintwein.common.exception.WorkspaceAccessDeniedException;
import com.nvrsocial.glintwein.notification.service.NotificationService;
import com.nvrsocial.glintwein.task.entity.Task;
import com.nvrsocial.glintwein.task.enums.TaskStatus;
import com.nvrsocial.glintwein.task.service.TaskService;
import com.nvrsocial.glintwein.user.entity.User;
import com.nvrsocial.glintwein.workspace.entity.Workspace;
import com.nvrsocial.glintwein.workspace.enums.WorkspaceRole;
import com.nvrsocial.glintwein.workspace.repository.WorkspaceMemberRepository;
import com.nvrsocial.glintwein.workspace.service.WorkspaceAccessService;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {
    private static final Long WORKSPACE_ID = 1L;
    private static final Long PROJECT_ID = 5L;
    private static final Long TASK_ID = 7L;
    private static final Long COMMENT_ID = 9L;

    @Mock
    private TaskCommentRepository taskCommentRepository;
    @Mock
    private TaskService taskService;
    @Mock
    private WorkspaceMemberRepository workspaceMemberRepository;
    @Mock
    private TaskActivityService taskActivityService;
    @Mock
    private NotificationService notificationService;

    private CommentService commentService;
    private Workspace workspace;
    private User author;
    private TaskComment comment;

    @BeforeEach
    void setUp() {
        commentService = new CommentService(taskCommentRepository, taskService, new WorkspaceAccessService(workspaceMemberRepository),
                taskActivityService, notificationService, new CommentMapper());
        workspace = workspace(WORKSPACE_ID);
        author = user(10L);
        Task task = task(TASK_ID, project(PROJECT_ID, workspace), TaskStatus.TODO, 0, author);
        comment = new TaskComment(task, author, "original");
        comment.setId(COMMENT_ID);
    }

    private void givenExistingComment() {
        when(taskCommentRepository.findByIdAndTaskId(COMMENT_ID, TASK_ID)).thenReturn(Optional.of(comment));
    }

    @ParameterizedTest
    @EnumSource(WorkspaceRole.class)
    void onlyAuthorCanEditComment(WorkspaceRole role) {
        User other = user(20L);
        when(workspaceMemberRepository.findByWorkspaceIdAndUserId(WORKSPACE_ID, other.getId()))
                .thenReturn(Optional.of(member(other, workspace, role)));
        givenExistingComment();

        assertThatThrownBy(() -> commentService.updateComment(WORKSPACE_ID, PROJECT_ID, TASK_ID, COMMENT_ID, other.getId(), new CommentRequest("hacked")))
                .isInstanceOf(WorkspaceAccessDeniedException.class);

        assertThat(comment.getContent()).isEqualTo("original");
        verify(taskCommentRepository, never()).saveAndFlush(any());
    }

    @Test
    void authorCanEditComment() {
        when(workspaceMemberRepository.findByWorkspaceIdAndUserId(WORKSPACE_ID, author.getId()))
                .thenReturn(Optional.of(member(author, workspace, WorkspaceRole.MEMBER)));
        givenExistingComment();
        when(taskCommentRepository.saveAndFlush(comment)).thenReturn(comment);

        CommentResponse response = commentService.updateComment(WORKSPACE_ID, PROJECT_ID, TASK_ID, COMMENT_ID, author.getId(), new CommentRequest("  edited  "));

        assertThat(response.getContent()).isEqualTo("edited");
        assertThat(comment.getContent()).isEqualTo("edited");
    }

    @Test
    void commentOfRemovedAuthorCannotBeEditedByAnyone() {
        comment.setAuthor(null);
        User owner = user(30L);
        when(workspaceMemberRepository.findByWorkspaceIdAndUserId(WORKSPACE_ID, owner.getId()))
                .thenReturn(Optional.of(member(owner, workspace, WorkspaceRole.OWNER)));
        givenExistingComment();

        assertThatThrownBy(() -> commentService.updateComment(WORKSPACE_ID, PROJECT_ID, TASK_ID, COMMENT_ID, owner.getId(), new CommentRequest("edit")))
                .isInstanceOf(WorkspaceAccessDeniedException.class);
    }
}
