package com.nvrsocial.glintwein.task.service;

import com.nvrsocial.glintwein.activity.enums.TaskActivityType;
import com.nvrsocial.glintwein.activity.service.TaskActivityService;
import com.nvrsocial.glintwein.common.exception.InvalidWorkspaceRequestException;
import com.nvrsocial.glintwein.common.exception.WorkspaceAccessDeniedException;
import com.nvrsocial.glintwein.notification.enums.NotificationType;
import com.nvrsocial.glintwein.notification.service.NotificationService;
import com.nvrsocial.glintwein.project.entity.Project;
import com.nvrsocial.glintwein.project.repository.ProjectRepository;
import com.nvrsocial.glintwein.task.component.TaskMapper;
import com.nvrsocial.glintwein.task.dto.AssignTaskRequest;
import com.nvrsocial.glintwein.task.dto.MoveTaskRequest;
import com.nvrsocial.glintwein.task.dto.TaskRequest;
import com.nvrsocial.glintwein.task.dto.TaskResponse;
import com.nvrsocial.glintwein.task.dto.UpdateTaskRequest;
import com.nvrsocial.glintwein.task.entity.Task;
import com.nvrsocial.glintwein.task.enums.TaskStatus;
import com.nvrsocial.glintwein.task.repository.TaskRepository;
import com.nvrsocial.glintwein.user.entity.User;
import com.nvrsocial.glintwein.workspace.entity.Workspace;
import com.nvrsocial.glintwein.workspace.enums.WorkspaceRole;
import com.nvrsocial.glintwein.workspace.repository.WorkspaceMemberRepository;
import com.nvrsocial.glintwein.workspace.service.WorkspaceAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.nvrsocial.glintwein.support.TestEntities.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {
    private static final Long WORKSPACE_ID = 1L;
    private static final Long PROJECT_ID = 5L;
    private static final Long ACTOR_ID = 10L;

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private WorkspaceMemberRepository workspaceMemberRepository;
    @Mock
    private TaskActivityService taskActivityService;
    @Mock
    private NotificationService notificationService;

    private TaskService taskService;
    private Workspace workspace;
    private Project project;
    private User actor;

    @BeforeEach
    void setUp() {
        taskService = new TaskService(taskRepository, projectRepository, workspaceMemberRepository,
                new WorkspaceAccessService(workspaceMemberRepository), taskActivityService, notificationService, new TaskMapper());
        workspace = workspace(WORKSPACE_ID);
        project = project(PROJECT_ID, workspace);
        actor = user(ACTOR_ID);
    }

    private void givenActorRole(WorkspaceRole role) {
        when(workspaceMemberRepository.findByWorkspaceIdAndUserId(WORKSPACE_ID, ACTOR_ID))
                .thenReturn(Optional.of(member(actor, workspace, role)));
    }

    private void givenLockedProject() {
        when(projectRepository.findByIdAndWorkspaceIdForUpdate(PROJECT_ID, WORKSPACE_ID)).thenReturn(Optional.of(project));
    }

    private void givenTask(Task task) {
        when(taskRepository.findByIdAndProjectId(task.getId(), PROJECT_ID)).thenReturn(Optional.of(task));
    }

    @Nested
    class Assignee {

        @Test
        void createTaskRejectsAssigneeOutsideWorkspace() {
            givenActorRole(WorkspaceRole.MEMBER);
            givenLockedProject();
            when(workspaceMemberRepository.findByWorkspaceIdAndUserId(WORKSPACE_ID, 99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.createTask(WORKSPACE_ID, PROJECT_ID, ACTOR_ID,
                    new TaskRequest("Title", null, null, null, 99L)))
                    .isInstanceOf(InvalidWorkspaceRequestException.class)
                    .hasMessageContaining("member");

            verify(taskRepository, never()).save(any());
        }

        @Test
        void assignTaskRejectsAssigneeOutsideWorkspace() {
            givenActorRole(WorkspaceRole.MEMBER);
            when(projectRepository.findByIdAndWorkspaceId(PROJECT_ID, WORKSPACE_ID)).thenReturn(Optional.of(project));
            Task task = task(7L, project, TaskStatus.TODO, 0, actor);
            givenTask(task);
            when(workspaceMemberRepository.findByWorkspaceIdAndUserId(WORKSPACE_ID, 99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.assignTask(WORKSPACE_ID, PROJECT_ID, 7L, ACTOR_ID, new AssignTaskRequest(99L)))
                    .isInstanceOf(InvalidWorkspaceRequestException.class);

            assertThat(task.getAssignee()).isNull();
            verifyNoInteractions(notificationService);
        }

        @Test
        void assignTaskToWorkspaceMemberNotifiesAssignee() {
            givenActorRole(WorkspaceRole.MEMBER);
            when(projectRepository.findByIdAndWorkspaceId(PROJECT_ID, WORKSPACE_ID)).thenReturn(Optional.of(project));
            Task task = task(7L, project, TaskStatus.TODO, 0, actor);
            givenTask(task);
            User assignee = user(20L);
            when(workspaceMemberRepository.findByWorkspaceIdAndUserId(WORKSPACE_ID, 20L))
                    .thenReturn(Optional.of(member(assignee, workspace, WorkspaceRole.MEMBER)));
            when(taskRepository.saveAndFlush(task)).thenReturn(task);

            TaskResponse response = taskService.assignTask(WORKSPACE_ID, PROJECT_ID, 7L, ACTOR_ID, new AssignTaskRequest(20L));

            assertThat(response.getAssigneeId()).isEqualTo(20L);
            assertThat(response.getAssigneeUsername()).isEqualTo("user20");
            verify(notificationService).notifyUser(eq(20L), eq(actor), eq(NotificationType.TASK_ASSIGNED), anyString(),
                    eq(WORKSPACE_ID), eq(PROJECT_ID), eq(7L));
        }
    }

    @Nested
    class Deletion {

        @Test
        void memberCannotDeleteTaskCreatedBySomeoneElse() {
            givenActorRole(WorkspaceRole.MEMBER);
            givenLockedProject();
            Task task = task(7L, project, TaskStatus.TODO, 0, user(20L));
            givenTask(task);

            assertThatThrownBy(() -> taskService.deleteTask(WORKSPACE_ID, PROJECT_ID, 7L, ACTOR_ID))
                    .isInstanceOf(WorkspaceAccessDeniedException.class);

            verify(taskRepository, never()).delete(any(Task.class));
        }

        @Test
        void memberCannotDeleteTaskWhoseCreatorWasDeleted() {
            givenActorRole(WorkspaceRole.MEMBER);
            givenLockedProject();
            Task task = task(7L, project, TaskStatus.TODO, 0, null);
            givenTask(task);

            assertThatThrownBy(() -> taskService.deleteTask(WORKSPACE_ID, PROJECT_ID, 7L, ACTOR_ID))
                    .isInstanceOf(WorkspaceAccessDeniedException.class);
        }

        @Test
        void memberCanDeleteOwnTask() {
            givenActorRole(WorkspaceRole.MEMBER);
            givenLockedProject();
            Task task = task(7L, project, TaskStatus.TODO, 0, actor);
            givenTask(task);
            when(taskRepository.findByProjectIdAndStatusOrderByPositionAsc(PROJECT_ID, TaskStatus.TODO)).thenReturn(List.of(task));

            taskService.deleteTask(WORKSPACE_ID, PROJECT_ID, 7L, ACTOR_ID);

            verify(taskRepository).delete(task);
        }

        @ParameterizedTest
        @EnumSource(value = WorkspaceRole.class, names = {"OWNER", "ADMIN"})
        void managerCanDeleteAnyTaskAndRemainingTasksAreRenumbered(WorkspaceRole role) {
            givenActorRole(role);
            givenLockedProject();
            User creator = user(20L);
            Task first = task(1L, project, TaskStatus.TODO, 0, creator);
            Task deleted = task(2L, project, TaskStatus.TODO, 1, creator);
            Task last = task(3L, project, TaskStatus.TODO, 2, creator);
            givenTask(deleted);
            when(taskRepository.findByProjectIdAndStatusOrderByPositionAsc(PROJECT_ID, TaskStatus.TODO))
                    .thenReturn(List.of(first, deleted, last));

            taskService.deleteTask(WORKSPACE_ID, PROJECT_ID, 2L, ACTOR_ID);

            verify(taskRepository).delete(deleted);
            assertThat(first.getPosition()).isZero();
            assertThat(last.getPosition()).isEqualTo(1);
        }
    }

    @Nested
    class DueDate {

        private Task task;

        @BeforeEach
        void setUp() {
            givenActorRole(WorkspaceRole.MEMBER);
            when(projectRepository.findByIdAndWorkspaceId(PROJECT_ID, WORKSPACE_ID)).thenReturn(Optional.of(project));
            task = task(7L, project, TaskStatus.TODO, 0, actor);
            task.setDueDate(LocalDate.of(2026, 12, 1));
            givenTask(task);
        }

        @Test
        void changingDueDateRecordsActivity() {
            when(taskRepository.saveAndFlush(task)).thenReturn(task);

            TaskResponse response = taskService.updateTask(WORKSPACE_ID, PROJECT_ID, 7L, ACTOR_ID,
                    new UpdateTaskRequest(null, null, null, LocalDate.of(2026, 12, 24), null));

            assertThat(response.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 24));
            verify(taskActivityService).record(task, actor, TaskActivityType.DUE_DATE_CHANGED, "2026-12-01", "2026-12-24");
        }

        @Test
        void clearDueDateRemovesIt() {
            when(taskRepository.saveAndFlush(task)).thenReturn(task);

            taskService.updateTask(WORKSPACE_ID, PROJECT_ID, 7L, ACTOR_ID, new UpdateTaskRequest(null, null, null, null, true));

            assertThat(task.getDueDate()).isNull();
            verify(taskActivityService).record(task, actor, TaskActivityType.DUE_DATE_CHANGED, "2026-12-01", null);
        }

        @Test
        void sameDueDateIsNotRecorded() {
            when(taskRepository.saveAndFlush(task)).thenReturn(task);

            taskService.updateTask(WORKSPACE_ID, PROJECT_ID, 7L, ACTOR_ID,
                    new UpdateTaskRequest(null, null, null, LocalDate.of(2026, 12, 1), null));

            verifyNoInteractions(taskActivityService);
        }

        @Test
        void dueDateAndClearDueDateTogetherAreRejected() {
            assertThatThrownBy(() -> taskService.updateTask(WORKSPACE_ID, PROJECT_ID, 7L, ACTOR_ID,
                    new UpdateTaskRequest(null, null, null, LocalDate.of(2026, 12, 24), true)))
                    .isInstanceOf(InvalidWorkspaceRequestException.class);

            assertThat(task.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        }
    }

    @Nested
    class Move {

        private final User creator = user(20L);
        private List<Task> todo;
        private List<Task> inProgress;

        @BeforeEach
        void setUp() {
            givenActorRole(WorkspaceRole.MEMBER);
            givenLockedProject();
            todo = column(TaskStatus.TODO, 1L, 2L, 3L, 4L);
            inProgress = column(TaskStatus.IN_PROGRESS, 11L, 12L);
        }

        private List<Task> column(TaskStatus status, Long... ids) {
            List<Task> tasks = new ArrayList<>();
            for (int i = 0; i < ids.length; i++) {
                tasks.add(task(ids[i], project, status, i, creator));
            }
            return tasks;
        }

        private void givenColumns() {
            lenient().when(taskRepository.findByProjectIdAndStatusOrderByPositionAsc(PROJECT_ID, TaskStatus.TODO)).thenReturn(todo);
            lenient().when(taskRepository.findByProjectIdAndStatusOrderByPositionAsc(PROJECT_ID, TaskStatus.IN_PROGRESS)).thenReturn(inProgress);
        }

        private TaskResponse move(Task task, TaskStatus status, Integer position) {
            givenTask(task);
            givenColumns();
            return taskService.moveTask(WORKSPACE_ID, PROJECT_ID, task.getId(), ACTOR_ID, new MoveTaskRequest(status, position));
        }

        private void assertColumn(List<Task> tasks, TaskStatus status, Long... expectedOrder) {
            List<Task> column = tasks.stream()
                    .filter(task -> task.getStatus() == status)
                    .sorted((a, b) -> Integer.compare(a.getPosition(), b.getPosition()))
                    .toList();

            assertThat(column).extracting(Task::getId).containsExactly(expectedOrder);
            for (int i = 0; i < column.size(); i++) {
                assertThat(column.get(i).getPosition()).isEqualTo(i);
            }
        }

        private List<Task> allTasks() {
            List<Task> all = new ArrayList<>(todo);
            all.addAll(inProgress);
            return all;
        }

        @Test
        void moveUpWithinColumn() {
            TaskResponse response = move(todo.get(2), TaskStatus.TODO, 0);

            assertThat(response.getPosition()).isZero();
            assertColumn(allTasks(), TaskStatus.TODO, 3L, 1L, 2L, 4L);
            verifyNoInteractions(taskActivityService, notificationService);
        }

        @Test
        void moveDownWithinColumn() {
            move(todo.get(0), TaskStatus.TODO, 2);

            assertColumn(allTasks(), TaskStatus.TODO, 2L, 3L, 1L, 4L);
        }

        @Test
        void moveWithinColumnBeyondItsSizePlacesTaskLast() {
            move(todo.get(1), TaskStatus.TODO, 100);

            assertColumn(allTasks(), TaskStatus.TODO, 1L, 3L, 4L, 2L);
        }

        @Test
        void moveBetweenColumnsRenumbersBothColumns() {
            Task moved = todo.get(1);

            TaskResponse response = move(moved, TaskStatus.IN_PROGRESS, 1);

            assertThat(response.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
            assertThat(response.getPosition()).isEqualTo(1);
            assertColumn(allTasks(), TaskStatus.TODO, 1L, 3L, 4L);
            assertColumn(allTasks(), TaskStatus.IN_PROGRESS, 11L, 2L, 12L);
            verify(taskActivityService).record(moved, actor, TaskActivityType.STATUS_CHANGED, "TODO", "IN_PROGRESS");
            verify(notificationService).notifyTaskParticipants(eq(moved), eq(actor), eq(NotificationType.TASK_STATUS_CHANGED), anyString());
        }

        @Test
        void moveBetweenColumnsBeyondTargetSizePlacesTaskLast() {
            move(todo.get(0), TaskStatus.IN_PROGRESS, 100);

            assertColumn(allTasks(), TaskStatus.TODO, 2L, 3L, 4L);
            assertColumn(allTasks(), TaskStatus.IN_PROGRESS, 11L, 12L, 1L);
        }

        @Test
        void moveWithoutPositionPlacesTaskLast() {
            move(todo.get(3), TaskStatus.IN_PROGRESS, null);

            assertColumn(allTasks(), TaskStatus.TODO, 1L, 2L, 3L);
            assertColumn(allTasks(), TaskStatus.IN_PROGRESS, 11L, 12L, 4L);
        }

        @Test
        void moveToEmptyColumn() {
            when(taskRepository.findByProjectIdAndStatusOrderByPositionAsc(PROJECT_ID, TaskStatus.IN_REVIEW)).thenReturn(new ArrayList<>());

            TaskResponse response = move(todo.get(0), TaskStatus.IN_REVIEW, 3);

            assertThat(response.getStatus()).isEqualTo(TaskStatus.IN_REVIEW);
            assertThat(response.getPosition()).isZero();
            assertColumn(allTasks(), TaskStatus.TODO, 2L, 3L, 4L);
        }
    }
}
