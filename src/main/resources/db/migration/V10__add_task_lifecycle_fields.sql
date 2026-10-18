ALTER TABLE tasks
    ADD COLUMN assignee_user_id BIGINT;

ALTER TABLE tasks
    ADD COLUMN due_date DATE;

ALTER TABLE tasks
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE tasks
    ADD CONSTRAINT fk_task_assignee
    FOREIGN KEY (assignee_user_id) REFERENCES users (id) ON DELETE SET NULL;

CREATE INDEX idx_task_project_status
    ON tasks (project_id, status, created_at DESC, id DESC);

CREATE INDEX idx_task_assignee
    ON tasks (assignee_user_id);
