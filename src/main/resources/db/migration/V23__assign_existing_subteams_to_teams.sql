-- Data migration: Assign all existing subteams to a default team
-- This migration creates a "Legacy Team" and assigns all orphaned subteams to it

-- Create a default team for existing subteams that don't have a team yet
INSERT INTO team (name, description, created_at)
SELECT 'Legacy Team', 'Team created during migration for existing subteams', CURRENT_TIMESTAMP
WHERE EXISTS (SELECT 1 FROM subteam WHERE team_id IS NULL);

-- Assign all orphaned subteams to the Legacy Team
UPDATE subteam 
SET team_id = (SELECT id FROM team WHERE name = 'Legacy Team')
WHERE team_id IS NULL;

-- Handle potential naming conflicts by appending subteam ID to duplicate names
-- This ensures uniqueness within the Legacy Team
WITH duplicates AS (
    SELECT s1.id, s1.name, s1.team_id
    FROM subteam s1
    WHERE EXISTS (
        SELECT 1 
        FROM subteam s2 
        WHERE s2.team_id = s1.team_id 
        AND s2.name = s1.name 
        AND s2.id < s1.id
    )
)
UPDATE subteam
SET name = subteam.name || ' (' || subteam.id || ')'
FROM duplicates
WHERE subteam.id = duplicates.id;
