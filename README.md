# Glintwein

Glintwein is a Java Spring Boot backend application for managing team workspaces, projects, and tasks. The project is currently under active development.

## Current Features

- User registration and login with input validation
- JWT-based authentication with Spring Security
- Secure password hashing with BCrypt
- Duplicate email and username checks
- Authenticated user profile endpoint
- Workspace creation and retrieval
- Automatic workspace ownership assignment (`OWNER` role)
- Workspace membership model with `OWNER`, `ADMIN`, and `MEMBER` roles
- Workspace member retrieval with access validation
- Role-based permissions for workspace member management
- Member creation by email (service layer)
- Duplicate workspace membership prevention
- Workspace retrieval by ID with membership validation
- Partial workspace updates for `OWNER` and `ADMIN`
- Workspace deletion restricted to `OWNER`
- REST endpoints for adding and removing workspace members
- Workspace member role updates with owner-only permissions
- Project creation, retrieval, updates, and deletion within workspaces
- Role-based access validation for project management
- Task creation, retrieval, updates, and deletion within projects
- Kanban board with `TODO`, `IN_PROGRESS`, `IN_REVIEW`, and `DONE` columns
- Moving tasks between columns and reordering them within a column
- Consistent task ordering under concurrent board updates
- Task priorities (`LOW`, `MEDIUM`, `HIGH`) and assignees restricted to workspace members
- Task due dates with an overdue filter
- Task filtering by status, priority, assignee and due date range
- Case-insensitive task search by title and description
- Paginated and sortable task lists
- "My tasks" across all workspaces of the authenticated user
- Automatic unassignment of tasks when a member leaves a workspace
- Task comments with author-based edit and delete permissions
- Task activity history (creation, field changes, moves, assignments, comments)
- In-app notifications for assignments, status changes, comments, and workspace invites
- Centralized API error handling
- PostgreSQL persistence with Flyway database migrations
- CORS configuration for the frontend
- `dev` and `prod` profiles, Docker image and Docker Compose deployment
- Unit and integration tests (Testcontainers) running on GitHub Actions

## Tech Stack

> Java 21 · Spring Boot · Spring Security · Spring Data JPA · PostgreSQL · Flyway · Docker Compose · Maven · JWT · JUnit · Mockito · Testcontainers · GitHub Actions

## Getting Started

Requirements: Java 21, Docker and Git. Maven is not required — the project uses the Maven Wrapper (`./mvnw`).

Clone the repository:

```bash
git clone https://github.com/nvrsocial/glintwein.git
cd glintwein
```

Create a `.env` file from the template:

```bash
cp .env.example .env
```

Open `.env` and set `DB_PASSWORD` to any password, and `JWT_SECRET` to a key generated with:

```bash
openssl rand -base64 32
```

Load the variables into your terminal (repeat this in every new terminal window):

```bash
set -a; source .env; set +a
```

### Run locally (`dev` profile)

Make sure Docker is running, then start PostgreSQL using Docker Compose:

```bash
docker compose up -d
```

Run the Spring Boot application:

```bash
./mvnw spring-boot:run
```

The `dev` profile is active by default: it connects to PostgreSQL on `localhost:5433` and logs SQL. The first run downloads Maven and all dependencies, so it may take a few minutes. Flyway creates the database tables automatically on startup.

The API will be available at `http://localhost:8080`.

To stop PostgreSQL:

```bash
docker compose down
```

PostgreSQL runs on port `5433` and uses a persistent Docker volume. To delete all data and start with an empty database, run `docker compose down -v`.

### Run with Docker (`prod` profile)

Fill in `.env` as described above, then build the image and start the application together with PostgreSQL:

```bash
docker compose --profile prod up -d --build
```

The API will be available at `http://localhost:8080`. The `prod` profile reads its settings from environment variables: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION` (seconds, default `3600`) and `CORS_ALLOWED_ORIGINS` (comma-separated, default `http://localhost:5173`). Docker Compose sets the database variables for you. To stop everything, run `docker compose --profile prod down`.

### Run tests

```bash
./mvnw verify
```

Tests start their own PostgreSQL container with Testcontainers, so only a running Docker is required — no `.env` and no local database. The same command runs on GitHub Actions for every push and pull request to `main`.

## API

### Authentication

- `POST /api/auth/register` — Register a new user
- `POST /api/auth/login` — Authenticate and receive a JWT

### Users

- `GET /api/users/me` — Get the authenticated user's profile
- `GET /api/users/me/tasks` — Get tasks assigned to the authenticated user in all of their workspaces, with `?status=`, `?priority=`, `?q=`, `?overdue=true`, pagination and sorting

### Workspaces

- `POST /api/workspaces` — Create a workspace and assign the creator as `OWNER`
- `GET /api/workspaces` — Get workspaces belonging to the authenticated user
- `GET /api/workspaces/{workspaceId}` — Get workspace details with membership validation
- `PATCH /api/workspaces/{workspaceId}` — Update workspace name and description (`OWNER`, `ADMIN`)
- `DELETE /api/workspaces/{workspaceId}` — Delete a workspace (`OWNER` only)

### Workspace Members

- `GET /api/workspaces/{workspaceId}/members` — Retrieve workspace members with access validation
- `POST /api/workspaces/{workspaceId}/members` — Add an existing user to a workspace by email (`OWNER`, `ADMIN`)
- `PATCH /api/workspaces/{workspaceId}/members/{userId}/role` — Update a member's role (`OWNER` only)
- `DELETE /api/workspaces/{workspaceId}/members/{userId}` — Remove a workspace member with role-based permissions

### Projects

- `POST /api/workspaces/{workspaceId}/projects` — Create a project within a workspace (`OWNER`, `ADMIN`)
- `GET /api/workspaces/{workspaceId}/projects` — Get all projects of a workspace (any member)
- `GET /api/workspaces/{workspaceId}/projects/{projectId}` — Get project details (any member)
- `PATCH /api/workspaces/{workspaceId}/projects/{projectId}` — Update project name and description (`OWNER`, `ADMIN`)
- `DELETE /api/workspaces/{workspaceId}/projects/{projectId}` — Delete a project and all its tasks (`OWNER`, `ADMIN`)

### Tasks

- `POST /api/workspaces/{workspaceId}/projects/{projectId}/tasks` — Create a task at the end of its column, `TODO` by default, with an optional `dueDate` (any member)
- `GET /api/workspaces/{workspaceId}/projects/{projectId}/tasks` — Get a page of project tasks, optionally filtered with `?status=`, `?priority=`, `?assigneeId=`, `?q=`, `?dueBefore=`, `?dueAfter=` and `?overdue=true` (any member)
- `GET /api/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}` — Get task details (any member)
- `PATCH /api/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}` — Update task title, description, priority and `dueDate`, or remove the due date with `{ "clearDueDate": true }` (any member)
- `PATCH /api/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}/assignee` — Assign a task to a workspace member, or unassign it with `{ "assigneeId": null }` (any member)
- `PATCH /api/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}/move` — Move a task to a column and position (any member)
- `DELETE /api/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}` — Delete a task (`OWNER`, `ADMIN`, or the task's creator)
- `GET /api/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}/activity` — Get the task's change history, oldest first (any member)

Task lists return `{ content, page, size, totalElements, totalPages }`. Use `?page=` (zero-based), `?size=` (default `20`, max `100`) and `?sort=field,asc|desc`, where `field` is `createdAt`, `dueDate`, `priority` or `position`; other fields return `400`. Without `?sort=`, project tasks are ordered by `position` when filtered by `status` and by `createdAt` otherwise. `?q=` searches title and description case-insensitively. `?dueBefore=` and `?dueAfter=` take `YYYY-MM-DD` dates and are inclusive. `?overdue=true` returns tasks whose due date has passed and that are not `DONE`. Tasks include `assigneeUsername`, `createdByUsername` and `dueDate`.

### Board

- `GET /api/workspaces/{workspaceId}/projects/{projectId}/board` — Get the project's Kanban board: `TODO`, `IN_PROGRESS`, `IN_REVIEW` and `DONE` columns with tasks in order (any member)

Each task has a `status` (its column) and a `position` (its zero-based index within the column). The move endpoint accepts `{ "status": "IN_PROGRESS", "position": 0 }`. If `position` is omitted or larger than the column, the task is placed last. The positions of the other tasks are shifted automatically.

### Comments

- `POST /api/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}/comments` — Add a comment to a task (any member)
- `GET /api/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}/comments` — Get task comments, oldest first (any member)
- `PATCH /api/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}/comments/{commentId}` — Edit a comment (author only)
- `DELETE /api/workspaces/{workspaceId}/projects/{projectId}/tasks/{taskId}/comments/{commentId}` — Delete a comment (`OWNER`, `ADMIN`, or the author)

### Notifications

- `GET /api/notifications` — Get the authenticated user's notifications, newest first, with `?unreadOnly=`, `?page=` and `?size=` (max 100)
- `GET /api/notifications/unread-count` — Get the number of unread notifications
- `PATCH /api/notifications/{notificationId}/read` — Mark a notification as read
- `PATCH /api/notifications/read-all` — Mark all notifications as read

Notifications are created when someone assigns you to a task, moves or comments on a task you created or are assigned to, or adds you to a workspace. You are never notified about your own actions.

Protected endpoints require a valid JWT in the `Authorization: Bearer <token>` header.

## Roles and Permissions

| Action | Who can |
|---|---|
| View a workspace, its members, projects, tasks, board, comments and activity | Any member |
| Update a workspace | `OWNER`, `ADMIN` |
| Delete a workspace | `OWNER` |
| Add a member | `OWNER`, `ADMIN` |
| Change a member's role between `MEMBER` and `ADMIN` | `OWNER` (not their own role; `OWNER` can't be granted) |
| Remove a member | `OWNER` (anyone except the owner), `ADMIN` (only `MEMBER`s) |
| Create, update or delete a project | `OWNER`, `ADMIN` |
| Create, update, assign or move a task | Any member (the assignee must be a workspace member) |
| Delete a task | `OWNER`, `ADMIN`, or the task's creator |
| Add a comment | Any member |
| Edit a comment | The comment's author |
| Delete a comment | `OWNER`, `ADMIN`, or the comment's author |

Non-members get `403`. Projects, tasks and comments are always looked up within the workspace and project from the URL, so IDs from another workspace return `404`.

## Data Model

```mermaid
erDiagram
    USERS ||--o{ WORKSPACE_MEMBERS : joins
    WORKSPACES ||--o{ WORKSPACE_MEMBERS : has
    WORKSPACES ||--o{ PROJECTS : contains
    PROJECTS ||--o{ TASKS : contains
    USERS |o--o{ TASKS : creates
    USERS |o--o{ TASKS : "is assigned"
    TASKS ||--o{ TASK_COMMENTS : has
    USERS |o--o{ TASK_COMMENTS : writes
    TASKS ||--o{ TASK_ACTIVITIES : records
    USERS |o--o{ TASK_ACTIVITIES : performs
    USERS ||--o{ NOTIFICATIONS : receives
    WORKSPACES ||--o{ NOTIFICATIONS : scopes

    USERS {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar password
    }
    WORKSPACES {
        bigint id PK
        varchar name
        text description
    }
    WORKSPACE_MEMBERS {
        bigint id PK
        bigint user_id FK
        bigint workspace_id FK
        varchar role "OWNER, ADMIN, MEMBER"
    }
    PROJECTS {
        bigint id PK
        bigint workspace_id FK
        varchar name
        text description
    }
    TASKS {
        bigint id PK
        bigint project_id FK
        varchar title
        varchar status "TODO, IN_PROGRESS, IN_REVIEW, DONE"
        varchar priority "LOW, MEDIUM, HIGH"
        int position
        date due_date
        bigint created_by FK
        bigint assignee_id FK
    }
    TASK_COMMENTS {
        bigint id PK
        bigint task_id FK
        bigint author_id FK
        text content
    }
    TASK_ACTIVITIES {
        bigint id PK
        bigint task_id FK
        bigint actor_id FK
        varchar type
        varchar old_value
        varchar new_value
    }
    NOTIFICATIONS {
        bigint id PK
        bigint recipient_id FK
        bigint workspace_id FK
        bigint task_id FK
        varchar type
        boolean is_read
    }
```

## Planned Features

- Real-time notification delivery (WebSocket or email)
- Refresh tokens and logout
- Frontend integration

> Glintwein is an ongoing project. New features and improvements will be added as development continues.
