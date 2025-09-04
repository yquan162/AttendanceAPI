-- Drop the existing check constraint
ALTER TABLE users DROP CONSTRAINT users_role_check;

-- Add the new check constraint with ROLE_COLEAD included
ALTER TABLE users ADD CONSTRAINT users_role_check
    CHECK (role IN ('ROLE_USER', 'ROLE_ADMIN', 'ROLE_SYSADMIN', 'ROLE_LEAD', 'ROLE_COLEAD'));

-- Add COLEAD access level (level 6) to ROLE_SYSADMIN
INSERT INTO role_access_level (role, level_id)
SELECT 'ROLE_SYSADMIN', id
FROM access_level
WHERE level = 6
  AND NOT EXISTS (
    SELECT 1 FROM role_access_level
    WHERE role = 'ROLE_SYSADMIN' AND level_id = access_level.id
);

-- Add COLEAD access level (level 6) to ROLE_ADMIN
INSERT INTO role_access_level (role, level_id)
SELECT 'ROLE_ADMIN', id
FROM access_level
WHERE level = 6
  AND NOT EXISTS (
    SELECT 1 FROM role_access_level
    WHERE role = 'ROLE_ADMIN' AND level_id = access_level.id
);

-- Add COLEAD access level (level 6) to ROLE_LEAD
INSERT INTO role_access_level (role, level_id)
SELECT 'ROLE_LEAD', id
FROM access_level
WHERE level = 6
  AND NOT EXISTS (
    SELECT 1 FROM role_access_level
    WHERE role = 'ROLE_LEAD' AND level_id = access_level.id
);

COMMENT ON COLUMN users.role IS 'User role: ROLE_USER, ROLE_ADMIN, ROLE_SYSADMIN, ROLE_LEAD, or ROLE_COLEAD';