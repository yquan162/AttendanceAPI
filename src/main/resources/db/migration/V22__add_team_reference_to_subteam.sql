-- Add team_id column to subteam table as NULLABLE first
-- This allows us to preserve existing subteam data
ALTER TABLE subteam 
ADD COLUMN team_id BIGINT REFERENCES team(id) ON DELETE RESTRICT;

-- Create index for common queries
CREATE INDEX idx_subteam_team_id ON subteam(team_id);

-- Add comment explaining the DELETE RESTRICT behavior
COMMENT ON COLUMN subteam.team_id IS 'Foreign key to team table. ON DELETE RESTRICT prevents team deletion if subteams exist. Currently nullable to allow data migration.';
