import {
    getToken,
    setToken,
    clearToken,
    login,
    fetchMe,
    onUnauthorized,
    ApiError,
    UnauthorizedError,
} from "./api.js";
import { initDayView, startDayView, stopDayView, getDayContext, showDayAt } from "./day.js";
import { initAppointmentForm, openAppointmentForm, stopAppointmentForm } from "./appointment-form.js";

const MSG_BAD_CREDENTIALS = "Λάθος όνομα χρήστη ή κωδικός";
const MSG_EMPTY_FIELDS = "Συμπλήρωσε όνομα χρήστη και κωδικό";
const MSG_GENERIC = "Κάτι πήγε στραβά. Δοκίμασε ξανά σε λίγο.";
const MSG_APPT_SAVED = "Καταχωρήθηκε";
const MSG_APPT_RESCHEDULED = "Η ώρα άλλαξε";

const el = {
    viewLoading: document.getElementById("view-loading"),
    viewLogin: document.getElementById("view-login"),
    viewSession: document.getElementById("view-session"),
    form: document.getElementById("login-form"),
    username: document.getElementById("username"),
    password: document.getElementById("password"),
    loginButton: document.getElementById("login-button"),
    loginError: document.getElementById("login-error"),
    sessionUsername: document.getElementById("session-username"),
    logoutButton: document.getElementById("logout-button"),
    panelDay: document.getElementById("panel-day"),
    panelForm: document.getElementById("panel-form"),
    newApptButton: document.getElementById("new-appt-button"),
};

let currentMe = null; // απάντηση του /api/auth/me για τη συνδεδεμένη

// ---- Προβολές ----

function show(view) {
    for (const v of [el.viewLoading, el.viewLogin, el.viewSession]) {
        v.hidden = v !== view;
    }
}

function showDayPanel() {
    el.panelForm.hidden = true;
    el.panelDay.hidden = false;
}

function showFormPanel() {
    el.panelDay.hidden = true;
    el.panelForm.hidden = false;
    window.scrollTo(0, 0);
}

function openReschedule(appointment) {
    showFormPanel();
    openAppointmentForm({ appointment, technicianId: appointment.technicianId });
}

function openNewAppointment() {
    const ctx = getDayContext();
    showFormPanel();
    openAppointmentForm({
        date: ctx.date,
        technicianId: ctx.technicianId,
        myTechnicianId: currentMe && currentMe.technicianId != null ? currentMe.technicianId : null,
    });
}

function showLogin() {
    stopAppointmentForm();
    showDayPanel();
    currentMe = null;
    stopDayView();
    el.password.value = "";
    setLoginBusy(false);
    show(el.viewLogin);
    el.username.focus();
}

function showSession(me) {
    // Μόνο textContent για δεδομένα από τον server.
    el.sessionUsername.textContent = me && typeof me.username === "string" ? me.username : "";
    currentMe = me;
    showDayPanel();
    show(el.viewSession);
    startDayView();
}

function showLoginError(message) {
    el.loginError.textContent = message;
    el.loginError.hidden = false;
}

function clearLoginError() {
    el.loginError.textContent = "";
    el.loginError.hidden = true;
}

function setLoginBusy(busy) {
    el.loginButton.disabled = busy;
    el.loginButton.textContent = busy ? "Σύνδεση…" : "Σύνδεση";
}

// ---- Ροές ----

async function loadSession() {
    try {
        const me = await fetchMe();
        showSession(me);
    } catch (err) {
        if (err instanceof UnauthorizedError) return; // ο handler έδειξε ήδη το login
        // Δίκτυο/server: κρατάμε το token, αλλά δείχνουμε τη φόρμα με μήνυμα.
        showLogin();
        showLoginError(MSG_GENERIC);
    }
}

async function handleLoginSubmit(event) {
    event.preventDefault();
    if (el.loginButton.disabled) return;
    clearLoginError();

    const username = el.username.value.trim();
    const password = el.password.value;
    if (username === "" || password === "") {
        showLoginError(MSG_EMPTY_FIELDS);
        return;
    }

    setLoginBusy(true);
    try {
        const token = await login(username, password);
        setToken(token);
        await loadSession();
    } catch (err) {
        if (err instanceof ApiError && err.status === 401) {
            showLoginError(MSG_BAD_CREDENTIALS);
        } else if (err instanceof ApiError && err.status === 400) {
            showLoginError(MSG_EMPTY_FIELDS);
        } else {
            showLoginError(MSG_GENERIC);
        }
        el.password.value = "";
        el.password.focus();
    } finally {
        setLoginBusy(false);
    }
}

function handleLogout() {
    clearToken();
    clearLoginError();
    showLogin();
}

// ---- Εκκίνηση ----

function init() {
    onUnauthorized(() => {
        clearLoginError();
        showLogin();
    });

    el.form.addEventListener("submit", handleLoginSubmit);
    el.logoutButton.addEventListener("click", handleLogout);
    initDayView({ onReschedule: openReschedule });
    initAppointmentForm({
        onSaved: (ymd, rescheduled) => {
            showDayPanel();
            window.scrollTo(0, 0);
            showDayAt(ymd, rescheduled ? MSG_APPT_RESCHEDULED : MSG_APPT_SAVED);
        },
        onCancel: (clientEdited) => {
            showDayPanel();
            if (clientEdited) showDayAt(getDayContext().date);
        },
    });
    el.newApptButton.addEventListener("click", openNewAppointment);

    if (getToken()) {
        show(el.viewLoading);
        loadSession();
    } else {
        showLogin();
    }
}

init();
