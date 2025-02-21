-- Add additional constraints for data integrity
ALTER TABLE users
    ADD CONSTRAINT check_username_format
        CHECK (username ~ '^[a-zA-Z0-9_\-.]{4,20}$');

ALTER TABLE meeting
    ADD CONSTRAINT check_meeting_points
        CHECK (points >= 1);

ALTER TABLE absence_request
    ADD CONSTRAINT check_absence_status
        CHECK (status IN ('PENDING', 'APPROVED', 'DENIED'));

ALTER TABLE attendance
    ADD CONSTRAINT check_attendance_status
        CHECK (status IN ('PRESENT', 'EXCUSED'));