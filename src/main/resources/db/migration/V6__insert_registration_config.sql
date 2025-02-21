INSERT INTO registration_config (id, enabled, last_modified_by, last_modified_time)
VALUES (1, true, 'system', extract(epoch from now())::bigint)
ON CONFLICT (id) DO NOTHING;