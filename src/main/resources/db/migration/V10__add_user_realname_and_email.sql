ALTER TABLE users
    ADD COLUMN real_name VARCHAR(255),
    ADD COLUMN email VARCHAR(255);

-- Set email to username@example.com for existing users
UPDATE users
SET email = username || '@example.com'
WHERE email IS NULL OR email = '';

-- Add constraints
ALTER TABLE users
    ALTER COLUMN email SET NOT NULL,
    ADD CONSTRAINT users_email_unique UNIQUE (email);