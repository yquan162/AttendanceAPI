-- Migration V20: Fix null meeting types in database
-- Set any null meeting_type values to 'GENERAL' as a safe default
UPDATE meeting
SET meeting_type = 'GENERAL'
WHERE meeting_type IS NULL;

-- Add NOT NULL constraint to prevent future null values
ALTER TABLE meeting
    ALTER COLUMN meeting_type SET NOT NULL;

-- Set default value to GENERAL for future inserts
ALTER TABLE meeting
    ALTER COLUMN meeting_type SET DEFAULT 'GENERAL';