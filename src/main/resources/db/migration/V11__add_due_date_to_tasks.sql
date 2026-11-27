ALTER TABLE tasks
    ADD COLUMN due_date DATE;

ALTER TABLE task_activities
    DROP CONSTRAINT chk_task_activities_type;

ALTER TABLE task_activities
    ADD CONSTRAINT chk_task_activities_type
        CHECK (type IN ('CREATED', 'TITLE_CHANGED', 'DESCRIPTION_CHANGED', 'PRIORITY_CHANGED',
                        'STATUS_CHANGED', 'ASSIGNEE_CHANGED', 'DUE_DATE_CHANGED', 'COMMENT_ADDED'));
