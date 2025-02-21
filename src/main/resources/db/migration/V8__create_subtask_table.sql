CREATE TYPE subtask_status AS ENUM ('TODO', 'IN_PROGRESS', 'DONE');

CREATE TABLE subtask (
                         id BIGSERIAL PRIMARY KEY,
                         title VARCHAR(255) NOT NULL,
                         description TEXT,
                         status VARCHAR(20) NOT NULL DEFAULT 'TODO', -- Changed from subtask_status to VARCHAR
                         created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
                         due_date TIMESTAMP WITH TIME ZONE,
                         subteam_id BIGINT NOT NULL REFERENCES subteam(id) ON DELETE CASCADE,
                         assigned_to BIGINT REFERENCES users(id) ON DELETE SET NULL,
                         created_by BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                         CONSTRAINT check_subtask_status CHECK (status IN ('TODO', 'IN_PROGRESS', 'DONE'))
);