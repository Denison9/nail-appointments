-- Seed δεδομένα (D9, D10): μαγαζιά, λογαριασμοί, υπηρεσίες, ωράριο.
-- Δοκιμαστικός κωδικός για όλες τις τεχνήτριες: test1234
-- ΠΟΤΕ πραγματικοί κωδικοί σε αυτό το αρχείο (ανεβαίνει στο GitHub).

-- Μαγαζιά
INSERT INTO shop (name) VALUES ('Μαγαζί μητέρας');
INSERT INTO shop (name) VALUES ('Φίλη από το σπίτι');

-- Τεχνήτριες
INSERT INTO technician (display_name, username, password_hash, shop_id)
VALUES ('Μαρία', 'maria', '$2a$10$AX4Wq1gGDqZ5judRLWr/ze5eelYIoq4YNApbYwIu3wkF6ghDsYSjK',
        (SELECT id FROM shop WHERE name = 'Μαγαζί μητέρας'));

INSERT INTO technician (display_name, username, password_hash, shop_id)
VALUES ('Ελένη', 'eleni', '$2a$10$AX4Wq1gGDqZ5judRLWr/ze5eelYIoq4YNApbYwIu3wkF6ghDsYSjK',
        (SELECT id FROM shop WHERE name = 'Μαγαζί μητέρας'));

INSERT INTO technician (display_name, username, password_hash, shop_id)
VALUES ('Σοφία', 'sofia', '$2a$10$AX4Wq1gGDqZ5judRLWr/ze5eelYIoq4YNApbYwIu3wkF6ghDsYSjK',
        (SELECT id FROM shop WHERE name = 'Φίλη από το σπίτι'));

-- Υπηρεσίες: μαγαζί μητέρας
INSERT INTO salon_service (name, default_duration_minutes, active, shop_id)
VALUES ('Ημιμόνιμο', 40, true, (SELECT id FROM shop WHERE name = 'Μαγαζί μητέρας'));
INSERT INTO salon_service (name, default_duration_minutes, active, shop_id)
VALUES ('Συντήρηση τζελ', 90, true, (SELECT id FROM shop WHERE name = 'Μαγαζί μητέρας'));
INSERT INTO salon_service (name, default_duration_minutes, active, shop_id)
VALUES ('Τζελ με σχέδια', 120, true, (SELECT id FROM shop WHERE name = 'Μαγαζί μητέρας'));

-- Υπηρεσίες: φίλη
INSERT INTO salon_service (name, default_duration_minutes, active, shop_id)
VALUES ('Ημιμόνιμο', 40, true, (SELECT id FROM shop WHERE name = 'Φίλη από το σπίτι'));
INSERT INTO salon_service (name, default_duration_minutes, active, shop_id)
VALUES ('Συντήρηση τζελ', 90, true, (SELECT id FROM shop WHERE name = 'Φίλη από το σπίτι'));

-- Ωράριο: Μαρία (Τρίτη με κενό, Τετάρτη συνεχές)
INSERT INTO working_hours (day_of_week, start_time, end_time, technician_id)
VALUES ('TUESDAY', '10:00', '14:00', (SELECT id FROM technician WHERE username = 'maria'));
INSERT INTO working_hours (day_of_week, start_time, end_time, technician_id)
VALUES ('TUESDAY', '17:00', '21:00', (SELECT id FROM technician WHERE username = 'maria'));
INSERT INTO working_hours (day_of_week, start_time, end_time, technician_id)
VALUES ('WEDNESDAY', '09:00', '17:00', (SELECT id FROM technician WHERE username = 'maria'));

-- Ωράριο: Ελένη (Τρίτη απόγευμα, Πέμπτη με κενό)
INSERT INTO working_hours (day_of_week, start_time, end_time, technician_id)
VALUES ('TUESDAY', '14:00', '21:00', (SELECT id FROM technician WHERE username = 'eleni'));
INSERT INTO working_hours (day_of_week, start_time, end_time, technician_id)
VALUES ('THURSDAY', '10:00', '14:00', (SELECT id FROM technician WHERE username = 'eleni'));
INSERT INTO working_hours (day_of_week, start_time, end_time, technician_id)
VALUES ('THURSDAY', '17:00', '21:00', (SELECT id FROM technician WHERE username = 'eleni'));

-- Ωράριο: Σοφία (Δευτέρα, Παρασκευή)
INSERT INTO working_hours (day_of_week, start_time, end_time, technician_id)
VALUES ('MONDAY', '11:00', '19:00', (SELECT id FROM technician WHERE username = 'sofia'));
INSERT INTO working_hours (day_of_week, start_time, end_time, technician_id)
VALUES ('FRIDAY', '11:00', '19:00', (SELECT id FROM technician WHERE username = 'sofia'));
