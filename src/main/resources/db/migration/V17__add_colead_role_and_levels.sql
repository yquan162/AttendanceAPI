-- Insert default access levels
INSERT INTO access_level (level, name, description) VALUES
    (6, 'COLEAD', 'Coleads of teams, under leads but has nearly the same permissions');

-- COLEAD gets levels 1-3 plus their own level 6
INSERT INTO role_access_level (role, level_id)
SELECT 'ROLE_COLEAD', id FROM access_level WHERE level IN (1, 2, 3, 6);