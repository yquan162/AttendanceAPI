-- Add scope column to meeting table with default value GLOBAL
ALTER TABLE meeting ADD COLUMN scope VARCHAR(20) NOT NULL DEFAULT 'GLOBAL';

-- Create junction table for multi-subteam meetings
CREATE TABLE meeting_subteam (
                                 meeting_id BIGINT NOT NULL REFERENCES meeting(id) ON DELETE CASCADE,
                                 subteam_id BIGINT NOT NULL REFERENCES subteam(id) ON DELETE CASCADE,
                                 PRIMARY KEY (meeting_id, subteam_id)
);

-- Add indexes for performance
CREATE INDEX idx_meeting_subteam_meeting_id ON meeting_subteam(meeting_id);
CREATE INDEX idx_meeting_subteam_subteam_id ON meeting_subteam(subteam_id);

-- Update existing meetings with subteam field to have SUBTEAM scope
UPDATE meeting SET scope = 'SUBTEAM' WHERE subteam IS NOT NULL AND subteam != '';

-- Add constraint to ensure scope is one of the allowed values
ALTER TABLE meeting ADD CONSTRAINT check_meeting_scope
    CHECK (scope IN ('GLOBAL', 'SUBTEAM', 'MULTI_SUBTEAM'));