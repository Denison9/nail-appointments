-- Κανόνες που ελέγχει ήδη η Java, τώρα και στη βάση (δεύτερο δίχτυ, όπως το V2).

-- Ένα ραντεβού τελειώνει μετά την έναρξή του.
ALTER TABLE appointment
    ADD CONSTRAINT appointment_valid_time CHECK (end_at > start_at);

-- Ένα διάστημα ωραρίου τελειώνει μετά την έναρξή του.
ALTER TABLE working_hours
    ADD CONSTRAINT working_hours_valid_interval CHECK (end_time > start_time);

-- Μια υπηρεσία έχει θετική διάρκεια.
ALTER TABLE salon_service
    ADD CONSTRAINT salon_service_positive_duration CHECK (default_duration_minutes > 0);

-- R11/R12: ACTIVE ⇔ χωρίς στοιχεία ακύρωσης, CANCELLED ⇔ με πότε και ποια ακύρωσε.
ALTER TABLE appointment
    ADD CONSTRAINT appointment_cancellation_consistency CHECK (
        (status = 'ACTIVE' AND cancelled_at IS NULL AND cancelled_by_id IS NULL)
        OR
        (status = 'CANCELLED' AND cancelled_at IS NOT NULL AND cancelled_by_id IS NOT NULL)
    );
