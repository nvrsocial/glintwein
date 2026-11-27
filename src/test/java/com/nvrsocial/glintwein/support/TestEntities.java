package com.nvrsocial.glintwein.support;

import com.nvrsocial.glintwein.project.entity.Project;
import com.nvrsocial.glintwein.task.entity.Task;
import com.nvrsocial.glintwein.task.enums.TaskPriority;
import com.nvrsocial.glintwein.task.enums.TaskStatus;
import com.nvrsocial.glintwein.user.entity.User;
import com.nvrsocial.glintwein.workspace.entity.Workspace;
import com.nvrsocial.glintwein.workspace.entity.WorkspaceMember;
import com.nvrsocial.glintwein.workspace.enums.WorkspaceRole;

public final class TestEntities {
    private TestEntities() {}

    public static User user(Long id) {
        User user = new User("user" + id, "user" + id + "@test.io", "hash");
        user.setId(id);
        return user;
    }

    public static Workspace workspace(Long id) {
        Workspace workspace = new Workspace("Workspace " + id, null);
        workspace.setId(id);
        return workspace;
    }

    public static WorkspaceMember member(User user, Workspace workspace, WorkspaceRole role) {
        WorkspaceMember member = new WorkspaceMember(user, workspace, role);
        member.setId(user.getId() * 100);
        return member;
    }

    public static Project project(Long id, Workspace workspace) {
        Project project = new Project(workspace, "Project " + id, null);
        project.setId(id);
        return project;
    }

    public static Task task(Long id, Project project, TaskStatus status, int position, User createdBy) {
        Task task = new Task(project, "Task " + id, null, status, TaskPriority.MEDIUM, position, createdBy, null);
        task.setId(id);
        return task;
    }
}
