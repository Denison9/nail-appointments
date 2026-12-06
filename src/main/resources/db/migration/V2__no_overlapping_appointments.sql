CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE appointment
    ADD CONSTRAINT no_overlapping_active_appointments
        EXCLUDE USING gist (
        technician_id WITH =,
        tsrange(start_at, end_at, '[)') WITH &&
        )
        WHERE (status = 'ACTIVE');