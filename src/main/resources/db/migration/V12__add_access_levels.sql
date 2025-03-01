-- Define access levels
CREATE TABLE access_level (
                              id BIGSERIAL PRIMARY KEY,
                              level INTEGER NOT NULL UNIQUE,
                              name VARCHAR(255) NOT NULL,
                              description TEXT
);

-- Map roles to access levels
CREATE TABLE role_access_level (
                                   role VARCHAR(50) NOT NULL,
                                   level_id BIGINT NOT NULL REFERENCES access_level(id) ON DELETE CASCADE,
                                   PRIMARY KEY (role, level_id)
);

-- Insert default access levels
INSERT INTO access_level (level, name, description) VALUES
                                                        (0, 'SYSTEM', 'Highest level system access for sysadmins'),
                                                        (1, 'ADMIN', 'Administrative access for admins'),
                                                        (2, 'TEAM_LEAD', 'Team leadership access'),
                                                        (3, 'MEMBER', 'Team member access'),
                                                        (4, 'USER', 'Basic user access');

-- Assign default access levels to existing roles
-- SYSADMIN has all levels (0-4)
INSERT INTO role_access_level (role, level_id)
SELECT 'ROLE_SYSADMIN', id FROM access_level;

-- ADMIN has levels 1-4
INSERT INTO role_access_level (role, level_id)
SELECT 'ROLE_ADMIN', id FROM access_level WHERE level >= 1;

-- LEAD has levels 2-4
INSERT INTO role_access_level (role, level_id)
SELECT 'ROLE_LEAD', id FROM access_level WHERE level >= 2;

-- USER has only level 4
INSERT INTO role_access_level (role, level_id)
SELECT 'ROLE_USER', id FROM access_level WHERE level = 4;