CREATE TABLE subtask_reminder (
                                  id BIGSERIAL PRIMARY KEY,
                                  subtask_id BIGINT NOT NULL,
                                  reminder_type VARCHAR(50) NOT NULL,
                                  sent_at TIMESTAMP NOT NULL,
                                  FOREIGN KEY (subtask_id) REFERENCES subtask(id)
)