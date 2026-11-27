ALTER TABLE tasks
    DROP CONSTRAINT chk_tasks_status;

ALTER TABLE tasks
    ADD CONSTRAINT chk_tasks_status
        CHECK (status IN ('TODO', 'IN_PROGRESS', 'IN_REVIEW', 'DONE'));
