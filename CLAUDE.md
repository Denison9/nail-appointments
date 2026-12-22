# nail-appointments

Απάντα στα ελληνικά. Οι αποφάσεις και οι κανόνες είναι στο `docs/design.md`.

## Κανόνες

- Τη λογική «σήμερα» (E18) στο `AvailabilityService` και το service της F5 τα γράφει ο Denison. Μην τα γράψεις.
- Όχι commit, push, deploy ή αλλαγές στον production server ή στη βάση του.
- Όχι νέα dependencies χωρίς να ρωτήσεις.
- Ακολούθα το στυλ των υπαρχόντων controllers, tests και JS.
- Όχι σχόλια στον κώδικα.
- Ποτέ μην αλλάζεις τα υπάρχοντα Flyway migrations, ούτε τα σχόλιά τους.

## Tests

`./mvnw test` (θέλει την PostgreSQL του `docker compose up -d`, χρησιμοποιεί τη βάση `nails_test`).
