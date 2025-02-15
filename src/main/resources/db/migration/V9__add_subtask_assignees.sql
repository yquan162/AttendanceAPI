ALTER TABLE subtask DROP COLUMN assigned_to;

CREATE TABLE subtask_assignee (
                                  subtask_id BIGINT NOT NULL REFERENCES subtask(id) ON DELETE CASCADE,
                                  user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                  assigned_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
                                  assigned_by BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                  PRIMARY KEY (subtask_id, user_id)
);