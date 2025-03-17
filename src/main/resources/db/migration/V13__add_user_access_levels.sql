-- Create table for mapping users to access levels
CREATE TABLE user_access_level (
                                   user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                   level_id BIGINT NOT NULL REFERENCES access_level(id) ON DELETE CASCADE,
                                   granted_by BIGINT NOT NULL REFERENCES users(id),
                                   granted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                   PRIMARY KEY (user_id, level_id)
);

-- Add indexes for performance
CREATE INDEX idx_user_access_level_user_id ON user_access_level(user_id);
CREATE INDEX idx_user_access_level_level_id ON user_access_level(level_id);

-- Add comments for documentation
COMMENT ON TABLE user_access_level IS 'Maps individual users to specific access levels, overriding or supplementing role-based access';
COMMENT ON COLUMN user_access_level.granted_by IS 'The user ID of the admin who granted this access level';
COMMENT ON COLUMN user_access_level.granted_at IS 'Timestamp when the access level was granted';