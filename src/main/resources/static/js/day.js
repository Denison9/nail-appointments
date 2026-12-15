// Οθόνη «Λίστα μέρας»: ραντεβού μιας ημέρας, φίλτρο τεχνήτριας, ακύρωση.
// Όλα τα δεδομένα μπαίνουν στο DOM μόνο με textContent / createElement.

import { apiFetch, ApiError, NetworkError, UnauthorizedError } from "./api.js";

const WEEKDAYS = ["Κυριακή", "Δευτέρα", "Τρίτη", "Τετάρτη", "Πέμπτη", "Παρασκευή", "Σάββατο"];
// Γενική πτώση, όπως λέγεται μαζί με ημερομηνία («17 Μαρτίου»).
const MONTHS = ["Ιανουαρίου", "Φεβρουαρίου", "Μαρτίου", "Απριλίου", "Μαΐου", "Ιουνίου",
    "Ιουλίου", "Αυγούστου", "Σεπτεμβρίου", "Οκτωβρίου", "Νοεμβρίου", "Δεκεμβρίου"];

const MSG_NETWORK = "Δεν υπάρχει σύνδεση με τον server. Έλεγξε το δίκτυο και δοκίμασε ξανά.";
const MSG_LOAD_FAILED = "Δεν ήταν δυνατή η φόρτωση των ραντεβού.";
const MSG_CANCEL_FAILED = "Η ακύρωση δεν έγινε. Δοκίμασε ξανά.";
const MSG_CANCELLED = "Ακυρώθηκε";

const el = {
    prev: document.getElementById("day-prev"),
    next: document.getElementById("day-next"),
    label: document.getElementById("day-label"),
    date: document.getElementById("day-date"),
    dateText: document.getElementById("day-date-text"),
    techWrap: document.getElementById("tech-filter-wrap"),
    tech: document.getElementById("tech-filter"),
    message: document.getElementById("day-message"),
    loading: document.getElementById("day-loading"),
    error: document.getElementById("day-error"),
    errorText: document.getElementById("day-error-text"),
    retry: document.getElementById("day-retry"),
    empty: document.getElementById("day-empty"),
    list: document.getElementById("day-list"),
    dialog: document.getElementById("cancel-dialog"),
    dialogSummary: document.getElementById("cancel-summary"),
    dialogError: document.getElementById("cancel-error"),
    dialogYes: document.getElementById("cancel-yes"),
    dialogNo: document.getElementById("cancel-no"),
    toast: document.getElementById("toast"),
};

const state = {
    day: todayLocal(),        // Date στις 12:00 τοπική ώρα (ασφαλές σε αλλαγές θερινής ώρας)
    technicianId: "",         // "" = Όλες
    technicians: null,        // null = δεν φορτώθηκαν ακόμη
    requestSeq: 0,            // για να αγνοούνται παλιές απαντήσεις
    cancelTarget: null,
    cancelBusy: false,
    toastTimer: 0,
};

// ---- Ημερομηνίες (πάντα τοπική ώρα, ποτέ toISOString) ----

function todayLocal() {
    const now = new Date();
    return new Date(now.getFullYear(), now.getMonth(), now.getDate(), 12);
}

function pad2(n) {
    return String(n).padStart(2, "0");
}

function toYmd(d) {
    return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
}

/** Εμφάνιση: πρώτα η μέρα, μετά ο μήνας (15/12/2026). */
function toDmy(d) {
    return `${pad2(d.getDate())}/${pad2(d.getMonth() + 1)}/${d.getFullYear()}`;
}

function fromYmd(s) {
    const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(s || "");
    if (!m) return null;
    const d = new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]), 12);
    return Number.isNaN(d.getTime()) ? null : d;
}

function addDays(d, n) {
    return new Date(d.getFullYear(), d.getMonth(), d.getDate() + n, 12);
}

function greekLabel(d) {
    return `${WEEKDAYS[d.getDay()]} ${d.getDate()} ${MONTHS[d.getMonth()]}`;
}

/** "2027-03-17T10:00:00" → "10:00", χωρίς new Date() (δεν υπάρχει ζώνη ώρας). */
function timeOf(localDateTime) {
    if (typeof localDateTime !== "string") return "";
    const t = localDateTime.split("T")[1] || "";
    return t.slice(0, 5);
}

function timeRange(appt) {
    return `${timeOf(appt.startAt)}–${timeOf(appt.endAt)}`;
}

function servicesText(appt) {
    const names = Array.isArray(appt.serviceNames) ? appt.serviceNames.map(String) : [];
    return names.sort((a, b) => a.localeCompare(b, "el")).join(" · ");
}

function str(v) {
    return typeof v === "string" ? v : "";
}

// ---- Μηνύματα ----

function errorMessage(err, fallback) {
    if (err instanceof NetworkError) return MSG_NETWORK;
    if (err instanceof ApiError && err.problem && typeof err.problem.detail === "string"
        && err.problem.detail !== "") {
        return err.problem.detail;
    }
    return fallback;
}

function showToast(text) {
    clearTimeout(state.toastTimer);
    el.toast.textContent = text;
    el.toast.hidden = false;
    state.toastTimer = setTimeout(() => {
        el.toast.hidden = true;
    }, 2500);
}

function showMessage(text) {
    el.message.textContent = text;
    el.message.hidden = text === "";
}

// ---- Καταστάσεις λίστας ----

function setListState(which, errorText = "") {
    el.loading.hidden = which !== "loading";
    el.error.hidden = which !== "error";
    el.empty.hidden = which !== "empty";
    el.list.hidden = which !== "list";
    el.errorText.textContent = errorText;
}

// ---- Ημερομηνία ----

function renderDate() {
    el.label.textContent = greekLabel(state.day);
    el.date.value = toYmd(state.day);
    el.dateText.textContent = toDmy(state.day);
}

function setDay(d) {
    state.day = d;
    showMessage("");
    renderDate();
    loadAppointments();
}

// ---- Τεχνήτριες ----

function renderTechnicians() {
    const techs = state.technicians || [];
    el.tech.replaceChildren();

    const all = document.createElement("option");
    all.value = "";
    all.textContent = "Όλες";
    el.tech.append(all);

    for (const t of techs) {
        const opt = document.createElement("option");
        opt.value = String(t.id);
        opt.textContent = str(t.displayName);
        el.tech.append(opt);
    }

    if (!techs.some((t) => String(t.id) === state.technicianId)) state.technicianId = "";
    el.tech.value = state.technicianId;
    el.techWrap.hidden = techs.length <= 1;
}

async function loadTechnicians() {
    const data = await apiFetch("/api/technicians");
    state.technicians = Array.isArray(data) ? data : [];
    renderTechnicians();
}

function showTechnicianName() {
    // Μόνο όταν βλέπουμε «Όλες» και υπάρχουν περισσότερες από μία.
    return state.technicianId === "" && (state.technicians || []).length !== 1;
}

// ---- Ραντεβού ----

function buildCard(appt) {
    const li = document.createElement("li");
    li.className = "appt";

    const top = document.createElement("div");
    top.className = "appt-top";

    const time = document.createElement("span");
    time.className = "appt-time";
    time.textContent = timeRange(appt);
    top.append(time);

    if (showTechnicianName() && str(appt.technicianName) !== "") {
        const tech = document.createElement("span");
        tech.className = "appt-tech";
        tech.textContent = appt.technicianName;
        top.append(tech);
    }
    li.append(top);

    const name = document.createElement("p");
    name.className = "appt-client";
    name.textContent = str(appt.clientName);
    li.append(name);

    const phone = str(appt.clientPhone).trim();
    if (phone !== "") {
        const a = document.createElement("a");
        a.className = "appt-phone";
        a.href = "tel:" + phone.replace(/[^\d+]/g, "");
        a.textContent = phone;
        li.append(a);
    }

    const services = servicesText(appt);
    if (services !== "") {
        const s = document.createElement("p");
        s.className = "appt-services";
        s.textContent = services;
        li.append(s);
    }

    const cancel = document.createElement("button");
    cancel.type = "button";
    cancel.className = "btn btn-danger-outline appt-cancel";
    cancel.textContent = "Ακύρωση";
    cancel.addEventListener("click", () => openCancelDialog(appt));
    li.append(cancel);

    return li;
}

function renderAppointments(appts) {
    el.list.replaceChildren(...appts.map(buildCard));
    setListState(appts.length === 0 ? "empty" : "list");
}

async function loadAppointments() {
    const seq = ++state.requestSeq;
    setListState("loading");

    try {
        if (state.technicians === null) {
            try {
                await loadTechnicians();
            } catch (err) {
                if (err instanceof UnauthorizedError) throw err;
                // Χωρίς λίστα τεχνητριών συνεχίζουμε με «Όλες»· ξαναδοκιμάζεται στο επόμενο φόρτωμα.
                state.technicians = null;
                el.techWrap.hidden = true;
            }
        }

        const params = new URLSearchParams({ date: toYmd(state.day) });
        if (state.technicianId !== "") params.set("technicianId", state.technicianId);
        const data = await apiFetch(`/api/appointments?${params}`);
        if (seq !== state.requestSeq) return;

        renderAppointments(Array.isArray(data) ? data : []);
    } catch (err) {
        if (seq !== state.requestSeq) return;
        if (err instanceof UnauthorizedError) return; // ο handler δείχνει το login
        el.list.replaceChildren();
        setListState("error", err instanceof NetworkError ? MSG_NETWORK : MSG_LOAD_FAILED);
    }
}

// ---- Ακύρωση ----

function setCancelBusy(busy) {
    state.cancelBusy = busy;
    el.dialogYes.disabled = busy;
    el.dialogNo.disabled = busy;
    el.dialogYes.textContent = busy ? "Ακύρωση…" : "Ναι, ακύρωση";
}

function openCancelDialog(appt) {
    state.cancelTarget = appt;
    const parts = [timeRange(appt), str(appt.clientName), servicesText(appt)].filter((p) => p !== "");
    el.dialogSummary.textContent = parts.join(" · ");
    el.dialogError.textContent = "";
    el.dialogError.hidden = true;
    setCancelBusy(false);
    el.dialog.showModal();
    el.dialogNo.focus();
}

function closeCancelDialog() {
    state.cancelTarget = null;
    setCancelBusy(false);
    if (el.dialog.open) el.dialog.close();
}

async function confirmCancel() {
    const appt = state.cancelTarget;
    if (!appt || state.cancelBusy) return;
    setCancelBusy(true);

    try {
        await apiFetch(`/api/appointments/${encodeURIComponent(appt.id)}/cancel`, { method: "POST" });
        closeCancelDialog();
        showMessage("");
        showToast(MSG_CANCELLED);
        loadAppointments();
    } catch (err) {
        if (err instanceof UnauthorizedError) {
            closeCancelDialog();
            return;
        }
        if (err instanceof ApiError && (err.status === 404 || err.status === 409)) {
            // Πιθανόν το ακύρωσε/άλλαξε ήδη συνάδελφος: δείχνουμε το μήνυμα και ανανεώνουμε.
            closeCancelDialog();
            showMessage(errorMessage(err, MSG_CANCEL_FAILED));
            loadAppointments();
            return;
        }
        // Δίκτυο / 5xx: μένουμε στο dialog για νέα προσπάθεια.
        setCancelBusy(false);
        el.dialogError.textContent = errorMessage(err, MSG_CANCEL_FAILED);
        el.dialogError.hidden = false;
    }
}

// ---- Δημόσιο API του module ----

/** Καλείται κάθε φορά που εμφανίζεται η οθόνη μετά από σύνδεση. */
export function startDayView() {
    state.day = todayLocal();
    state.technicianId = "";
    state.technicians = null;
    showMessage("");
    renderDate();
    loadAppointments();
}

/** Καλείται στην αποσύνδεση / λήξη token: κλείνει ό,τι είναι ανοιχτό. */
export function stopDayView() {
    state.requestSeq++;
    closeCancelDialog();
    clearTimeout(state.toastTimer);
    el.toast.hidden = true;
    el.list.replaceChildren();
}

export function initDayView() {
    el.prev.addEventListener("click", () => setDay(addDays(state.day, -1)));
    el.next.addEventListener("click", () => setDay(addDays(state.day, 1)));

    // Στο λάπτοπ το κλικ στο input δεν ανοίγει πάντα μόνο του το ημερολόγιο.
    el.date.addEventListener("click", () => {
        if (typeof el.date.showPicker === "function") {
            try {
                el.date.showPicker();
            } catch {
                // π.χ. ήδη ανοιχτό· αγνοείται
            }
        }
    });

    el.date.addEventListener("change", () => {
        const d = fromYmd(el.date.value);
        if (d) setDay(d);
        else renderDate(); // άδειο/άκυρο πεδίο: επαναφορά
    });

    el.tech.addEventListener("change", () => {
        state.technicianId = el.tech.value;
        showMessage("");
        loadAppointments();
    });

    el.retry.addEventListener("click", () => loadAppointments());

    el.dialogYes.addEventListener("click", confirmCancel);
    el.dialogNo.addEventListener("click", () => {
        if (!state.cancelBusy) closeCancelDialog();
    });
    // Esc: όχι όσο τρέχει το αίτημα.
    el.dialog.addEventListener("cancel", (event) => {
        if (state.cancelBusy) event.preventDefault();
        else state.cancelTarget = null;
    });
}
