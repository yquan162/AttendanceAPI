-- This migration should be run AFTER all existing subteams have been assigned to teams
-- Verify all subteams have team_id before running this migration:
-- SELECT COUNT(*) FROM subteam WHERE team_id IS NULL;

-- Make team_id NOT NULL now that all subteams should have a team assigned
ALTER TABLE subteam 
ALTER COLUMN team_id SET NOT NULL;

-- Modify the unique constraint for subteam names
-- Drop the old global unique constraint
ALTER TABLE subteam DROP CONSTRAINT IF EXISTS subteam_name_key;

-- Create new unique constraint: subteam names must be unique within their team
CREATE UNIQUE INDEX unique_subteam_name_within_team 
    ON subteam (team_id, name);

-- Update comment
COMMENT ON COLUMN subteam.team_id IS 'Foreign key to team table. ON DELETE RESTRICT prevents team deletion if subteams exist. NOT NULL enforced.';
