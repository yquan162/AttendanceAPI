-- Add user_id column to existing table
ALTER TABLE subtask_reminder ADD COLUMN user_id BIGINT;

-- Add foreign key constraint
ALTER TABLE subtask_reminder ADD CONSTRAINT fk_subtask_reminder_user
    FOREIGN KEY (user_id) REFERENCES users(id);

-- Create index for performance
CREATE INDEX idx_subtask_reminder_user_task_type
    ON subtask_reminder(subtask_id, user_id, reminder_type);