CREATE TABLE registration_config (
                                     id BIGINT PRIMARY KEY DEFAULT 1,
                                     enabled BOOLEAN NOT NULL DEFAULT true,
                                     last_modified_by VARCHAR(255),
                                     last_modified_time BIGINT,
                                     modified_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
                                     CONSTRAINT registration_config_single_row CHECK (id = 1)
);

-- Insert initial row
INSERT INTO registration_config (id, enabled, last_modified_by, last_modified_time)
VALUES (1, true, 'system', extract(epoch from now())::bigint);