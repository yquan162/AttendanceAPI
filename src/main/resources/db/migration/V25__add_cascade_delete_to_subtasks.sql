-- V25__add_cascade_delete_to_subtasks.sql
-- Add ON DELETE CASCADE to subtask foreign key

-- Drop existing constraint if it exists
ALTER TABLE subtask 
DROP CONSTRAINT IF EXISTS fk_subtask_subteam;

-- Add new constraint with CASCADE
ALTER TABLE subtask 
ADD CONSTRAINT fk_subtask_subteam 
FOREIGN KEY (subteam_id) 
REFERENCES subteam(id) 
ON DELETE CASCADE;
