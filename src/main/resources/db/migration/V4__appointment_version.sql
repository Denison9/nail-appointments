-- Optimistic locking (@Version στο Appointment): μετρητής αλλαγών ανά ραντεβού.
-- DEFAULT 0 ώστε τα υπάρχοντα ραντεβού να πάρουν έκδοση 0.
ALTER TABLE appointment
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
