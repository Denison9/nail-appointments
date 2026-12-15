// Κοινές βοηθητικές: ημερομηνίες (πάντα τοπική ώρα, ποτέ toISOString), μηνύματα σφάλματος,
// native ημερολόγιο.

import { ApiError, NetworkError } from "./api.js";

export const MSG_NETWORK = "Δεν υπάρχει σύνδεση με τον server. Έλεγξε το δίκτυο και δοκίμασε ξανά.";

// ---- Ημερομηνίες ----

/** Σήμερα στις 12:00 τοπική ώρα (ασφαλές σε αλλαγές θερινής ώρας). */
export function todayLocal() {
    const now = new Date();
    return new Date(now.getFullYear(), now.getMonth(), now.getDate(), 12);
}

export function pad2(n) {
    return String(n).padStart(2, "0");
}

export function toYmd(d) {
    return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
}

/** Εμφάνιση: πρώτα η μέρα, μετά ο μήνας (15/12/2026). */
export function toDmy(d) {
    return `${pad2(d.getDate())}/${pad2(d.getMonth() + 1)}/${d.getFullYear()}`;
}

/** "YYYY-MM-DD" → Date στις 12:00 τοπική ώρα, ή null αν δεν είναι έγκυρη. */
export function fromYmd(s) {
    const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(s || "");
    if (!m) return null;
    const d = new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]), 12);
    return Number.isNaN(d.getTime()) ? null : d;
}

// ---- Μηνύματα ----

/** Μήνυμα για τη χρήστρια: δίκτυο → γενικό μήνυμα δικτύου, ApiError με detail → το detail, αλλιώς fallback. */
export function errorMessage(err, fallback) {
    if (err instanceof NetworkError) return MSG_NETWORK;
    if (err instanceof ApiError && err.problem && typeof err.problem.detail === "string"
        && err.problem.detail !== "") {
        return err.problem.detail;
    }
    return fallback;
}

// ---- Native ημερολόγιο ----

/** Στο λάπτοπ το κλικ σε <input type="date"> δεν ανοίγει πάντα μόνο του το ημερολόγιο. */
export function enableDatePicker(input) {
    input.addEventListener("click", () => {
        if (typeof input.showPicker === "function") {
            try {
                input.showPicker();
            } catch {
                // π.χ. ήδη ανοιχτό· αγνοείται
            }
        }
    });
}
