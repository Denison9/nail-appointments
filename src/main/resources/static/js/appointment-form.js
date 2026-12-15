// Οθόνη «Νέο ραντεβού»: Πελάτισσα · Υπηρεσίες & Διάρκεια · Ημέρα & Ώρα · Τεχνήτρια.
// Όλα τα δεδομένα μπαίνουν στο DOM μόνο με textContent / createElement.
// Ημερομηνίες/ώρες: τοπικές, χτίζονται ως string από τα πεδία (ποτέ Date → ISO).

import { apiFetch, ApiError, UnauthorizedError } from "./api.js";
import { pad2, toYmd, toDmy, fromYmd, todayLocal, errorMessage, enableDatePicker } from "./util.js";

const SEARCH_MIN_CHARS = 2;
const SEARCH_DEBOUNCE_MS = 300;
const NAME_MAX = 100;
const PHONE_MAX = 30;
const DURATION_MIN = 1;
const DURATION_MAX = 720;

const MSG_LOAD_FAILED = "Δεν ήταν δυνατή η φόρτωση υπηρεσιών και τεχνητριών.";
const MSG_SEARCHING = "Αναζήτηση…";
const MSG_NO_CLIENTS = "Καμία πελάτισσα";
const MSG_SEARCH_FAILED = "Η αναζήτηση δεν έγινε. Δοκίμασε ξανά.";
const MSG_CLIENT_SAVE_FAILED = "Η πελάτισσα δεν αποθηκεύτηκε. Δοκίμασε ξανά.";
const MSG_SAVE_FAILED = "Το ραντεβού δεν αποθηκεύτηκε. Δοκίμασε ξανά.";
const MSG_WARNING_FALLBACK = "Το ραντεβού θέλει επιβεβαίωση πριν καταχωρηθεί.";
const DATE_PLACEHOLDER = "ΗΗ/ΜΜ/ΕΕΕΕ";

const ERR = {
    client: "Διάλεξε πελάτισσα ή πρόσθεσε νέα.",
    services: "Διάλεξε τουλάχιστον μία υπηρεσία.",
    duration: `Γράψε διάρκεια σε λεπτά, ακέραιο από ${DURATION_MIN} έως ${DURATION_MAX}.`,
    date: "Διάλεξε ημερομηνία.",
    time: "Διάλεξε ώρα.",
    tech: "Διάλεξε τεχνήτρια.",
    nameEmpty: "Γράψε το όνομα.",
    nameLong: `Το όνομα είναι πολύ μεγάλο (έως ${NAME_MAX} χαρακτήρες).`,
    phoneEmpty: "Γράψε το τηλέφωνο.",
    phoneLong: `Το τηλέφωνο είναι πολύ μεγάλο (έως ${PHONE_MAX} χαρακτήρες).`,
};

const $ = (id) => document.getElementById(id);

const el = {
    form: $("appt-form"),
    // Πελάτισσα
    clientSelected: $("client-selected"),
    selectedName: $("client-selected-name"),
    selectedPhone: $("client-selected-phone"),
    clientChange: $("client-change"),
    clientPicker: $("client-picker"),
    searchBlock: $("client-search-block"),
    search: $("client-search"),
    searchStatus: $("client-search-status"),
    searchError: $("client-search-error"),
    results: $("client-results"),
    clientNew: $("client-new"),
    newForm: $("client-new-form"),
    newName: $("new-client-name"),
    newNameError: $("new-client-name-error"),
    newPhone: $("new-client-phone"),
    newPhoneError: $("new-client-phone-error"),
    newError: $("new-client-error"),
    newSave: $("new-client-save"),
    newCancel: $("new-client-cancel"),
    clientError: $("client-error"),
    // Υπηρεσίες & διάρκεια
    optionsLoading: $("options-loading"),
    optionsError: $("options-error"),
    optionsErrorText: $("options-error-text"),
    optionsRetry: $("options-retry"),
    servicesEmpty: $("services-empty"),
    servicesList: $("services-list"),
    servicesError: $("services-error"),
    duration: $("appt-duration"),
    durationReset: $("duration-reset"),
    durationError: $("duration-error"),
    // Ημέρα & ώρα
    date: $("appt-date"),
    dateText: $("appt-date-text"),
    dateError: $("date-error"),
    hour: $("appt-hour"),
    minute: $("appt-minute"),
    timeNow: $("time-now"),
    timeError: $("time-error"),
    // Τεχνήτρια
    techSection: $("tech-section"),
    tech: $("appt-tech"),
    techError: $("tech-error"),
    // Ενέργειες
    formError: $("form-error"),
    save: $("appt-save"),
    cancel: $("appt-cancel"),
    // «Μήπως είναι αυτή;»
    dupDialog: $("dup-dialog"),
    dupList: $("dup-list"),
    dupError: $("dup-error"),
    dupBack: $("dup-back"),
    dupNew: $("dup-new"),
    // «Είσαι σίγουρη;»
    warnDialog: $("warn-dialog"),
    warnDetail: $("warn-detail"),
    warnNo: $("warn-no"),
    warnYes: $("warn-yes"),
};

// Κάθε σφάλμα πεδίου: [στοιχείο μηνύματος, πεδίο που σημειώνεται aria-invalid].
const FIELD = {
    client: [el.clientError, el.search],
    services: [el.servicesError, null],
    duration: [el.durationError, el.duration],
    date: [el.dateError, el.date],
    time: [el.timeError, el.hour],
    tech: [el.techError, el.tech],
    newName: [el.newNameError, el.newName],
    newPhone: [el.newPhoneError, el.newPhone],
};

const state = {
    session: 0,             // αυξάνεται σε κάθε άνοιγμα/κλείσιμο: οι παλιές απαντήσεις αγνοούνται
    context: null,          // { date, technicianId, myTechnicianId }
    loaded: false,
    services: [],
    technicians: [],
    client: null,           // { id, fullName, phone }
    searchSeq: 0,
    searchTimer: 0,
    durationTouched: false,
    date: "",               // "YYYY-MM-DD"
    clientBusy: false,
    pendingClient: null,    // { fullName, phone } περιμένει απόφαση στο «Μήπως είναι αυτή;»
    dupBusy: false,
    saveBusy: false,
    pendingBody: null,      // σώμα που πήρε 422, για ξαναστείλιμο με confirmWarnings: true
    warnBusy: false,
};

let callbacks = { onSaved: () => {}, onCancel: () => {} };

// ---- Βοηθητικές ----

function str(v) {
    return typeof v === "string" ? v : "";
}

/** Τηλέφωνο: trim, χωρίς κενά, -, ., (, ), και + μόνο στην αρχή. */
export function normalizePhone(value) {
    const s = String(value ?? "").trim().replace(/[\s\-.()]/g, "");
    const plus = s.startsWith("+") ? "+" : "";
    return plus + s.replace(/\+/g, "");
}

/** Μοιάζει με τηλέφωνο: μόνο ψηφία, κενά, -, ., (, ) και + στην αρχή (με τουλάχιστον ένα ψηφίο). */
function looksLikePhone(text) {
    return /^\+?[\d\s\-.()]+$/.test(text) && /\d/.test(text);
}

function setFieldError(key, text) {
    const [msg, input] = FIELD[key];
    msg.textContent = text;
    msg.hidden = text === "";
    if (input) {
        if (text === "") input.removeAttribute("aria-invalid");
        else input.setAttribute("aria-invalid", "true");
    }
}

function clearFieldErrors(keys) {
    for (const key of keys) setFieldError(key, "");
}

function showFormError(text) {
    el.formError.textContent = text;
    el.formError.hidden = text === "";
}

// ---- Κλείδωμα κουμπιών όσο τρέχει αίτημα ----

function updateSaveEnabled() {
    el.save.disabled = state.saveBusy || !state.loaded || state.services.length === 0;
}

function setSaveBusy(busy) {
    state.saveBusy = busy;
    el.save.textContent = busy ? "Αποθήκευση…" : "Αποθήκευση";
    el.cancel.disabled = busy;
    updateSaveEnabled();
}

function setClientBusy(busy) {
    state.clientBusy = busy;
    el.newSave.disabled = busy;
    el.newCancel.disabled = busy;
    el.newSave.textContent = busy ? "Έλεγχος…" : "Προσθήκη πελάτισσας";
}

function setDupBusy(busy) {
    state.dupBusy = busy;
    for (const b of el.dupDialog.querySelectorAll("button")) b.disabled = busy;
    el.dupNew.textContent = busy ? "Αποθήκευση…" : "Όχι, νέα πελάτισσα";
}

function setWarnBusy(busy) {
    state.warnBusy = busy;
    el.warnYes.disabled = busy;
    el.warnNo.disabled = busy;
    el.warnYes.textContent = busy ? "Καταχώρηση…" : "Ναι, καταχώρηση";
}

// ---- Φόρτωση υπηρεσιών & τεχνητριών ----

function setOptionsState(which, errorText = "") {
    el.optionsLoading.hidden = which !== "loading";
    el.optionsError.hidden = which !== "error";
    el.optionsErrorText.textContent = errorText;
}

async function loadOptions() {
    const session = state.session;
    state.loaded = false;
    updateSaveEnabled();
    setOptionsState("loading");

    try {
        const [services, technicians] = await Promise.all([
            apiFetch("/api/services"),
            apiFetch("/api/technicians"),
        ]);
        if (session !== state.session) return;

        state.services = Array.isArray(services) ? services : [];
        state.technicians = Array.isArray(technicians) ? technicians : [];
        state.loaded = true;
        setOptionsState("done");
        renderServices();
        renderTechnicians();
        updateSaveEnabled();
    } catch (err) {
        if (session !== state.session || err instanceof UnauthorizedError) return;
        setOptionsState("error", errorMessage(err, MSG_LOAD_FAILED));
    }
}

// ---- Υπηρεσίες & διάρκεια ----

function minutesOf(service) {
    const n = Number(service.defaultDurationMinutes);
    return Number.isInteger(n) && n > 0 ? n : 0;
}

function renderServices() {
    const items = state.services.map((s) => {
        const li = document.createElement("li");
        const label = document.createElement("label");
        label.className = "check";

        const input = document.createElement("input");
        input.type = "checkbox";
        input.value = String(s.id);
        input.addEventListener("change", onServicesChanged);

        const name = document.createElement("span");
        name.className = "check-name";
        name.textContent = str(s.name);

        const mins = document.createElement("span");
        mins.className = "check-mins";
        mins.textContent = `${minutesOf(s)}'`;

        label.append(input, name, mins);
        li.append(label);
        return li;
    });

    el.servicesList.replaceChildren(...items);
    el.servicesList.hidden = items.length === 0;
    el.servicesEmpty.hidden = !state.loaded || items.length !== 0;
}

function selectedServices() {
    const checked = el.servicesList.querySelectorAll("input[type=checkbox]:checked");
    const result = [];
    for (const input of checked) {
        const s = state.services.find((x) => String(x.id) === input.value);
        if (s) result.push(s);
    }
    return result;
}

function servicesSum() {
    return selectedServices().reduce((sum, s) => sum + minutesOf(s), 0);
}

function renderDurationReset() {
    const sum = servicesSum();
    const show = state.durationTouched && sum > 0;
    el.durationReset.hidden = !show;
    el.durationReset.textContent = show ? `Επαναφορά (${sum}')` : "";
}

function onServicesChanged() {
    setFieldError("services", "");
    if (!state.durationTouched) {
        const sum = servicesSum();
        el.duration.value = sum > 0 ? String(sum) : "";
        setFieldError("duration", "");
    }
    renderDurationReset();
}

function resetDuration() {
    const sum = servicesSum();
    el.duration.value = sum > 0 ? String(sum) : "";
    state.durationTouched = false;
    setFieldError("duration", "");
    renderDurationReset();
    el.duration.focus();
}

// ---- Τεχνήτρια ----

function renderTechnicians() {
    const techs = state.technicians;
    const ids = techs.map((t) => String(t.id));
    const ctx = state.context;

    let selected = "";
    if (ctx.technicianId !== "" && ids.includes(ctx.technicianId)) {
        selected = ctx.technicianId;
    } else if (ctx.myTechnicianId !== null && ids.includes(String(ctx.myTechnicianId))) {
        selected = String(ctx.myTechnicianId);
    } else if (ids.length === 1) {
        selected = ids[0];
    }

    el.tech.replaceChildren();
    if (selected === "") {
        const placeholder = document.createElement("option");
        placeholder.value = "";
        placeholder.textContent = "Διάλεξε τεχνήτρια";
        el.tech.append(placeholder);
    }
    for (const t of techs) {
        const opt = document.createElement("option");
        opt.value = String(t.id);
        opt.textContent = str(t.displayName);
        el.tech.append(opt);
    }
    el.tech.value = selected;

    // Μία τεχνήτρια: το πεδίο κρύβεται, αλλά το id της στέλνεται κανονικά.
    el.techSection.hidden = techs.length === 1;
}

// ---- Ημέρα & ώρα ----

function setDate(ymd) {
    const d = fromYmd(ymd);
    state.date = d ? ymd : "";
    el.date.value = state.date;
    el.dateText.textContent = d ? toDmy(d) : DATE_PLACEHOLDER;
}

const MINUTE_STEP = 5;

/** Γεμίζει ένα <select> με κενή πρώτη επιλογή «--» και τιμές "00", "01", … */
function fillTimeSelect(select, count, step) {
    const empty = document.createElement("option");
    empty.value = "";
    empty.textContent = "--";
    select.append(empty);
    for (let n = 0; n < count; n += step) {
        const opt = document.createElement("option");
        opt.value = pad2(n);
        opt.textContent = pad2(n);
        select.append(opt);
    }
}

/**
 * Walk-in: ώρα = το επόμενο πολλαπλάσιο των 5 λεπτών ΑΥΣΤΗΡΑ μετά το τώρα
 * (10:04:59 → 10:05, 10:05:00 → 10:10), ώστε να μη φτάσει στον server ως παρελθόν.
 * Μετά τα μεσάνυχτα αλλάζει και η ημερομηνία (το Date κάνει τη μεταφορά).
 */
function setNow() {
    const now = new Date();
    const minutesNow = now.getHours() * 60 + now.getMinutes()
        + (now.getSeconds() * 1000 + now.getMilliseconds()) / 60000;
    const next = (Math.floor(minutesNow / MINUTE_STEP) + 1) * MINUTE_STEP;
    const t = new Date(now.getFullYear(), now.getMonth(), now.getDate(), 0, next);
    setDate(toYmd(t));
    el.hour.value = pad2(t.getHours());
    el.minute.value = pad2(t.getMinutes());
    clearFieldErrors(["date", "time"]);
}

/** "HH:mm" μόνο αν έχουν επιλεγεί ΚΑΙ ώρα ΚΑΙ λεπτά, αλλιώς "". */
function timeValue() {
    const h = el.hour.value;
    const m = el.minute.value;
    if (!/^([01]\d|2[0-3])$/.test(h) || !/^[0-5]\d$/.test(m)) return "";
    return `${h}:${m}`;
}

// ---- Αναζήτηση πελάτισσας ----

function renderSearch(mode, errorText = "") {
    el.searchStatus.hidden = mode !== "searching" && mode !== "none";
    el.searchStatus.textContent = mode === "searching" ? MSG_SEARCHING
        : mode === "none" ? MSG_NO_CLIENTS : "";
    el.searchError.hidden = mode !== "error";
    el.searchError.textContent = mode === "error" ? errorText : "";
    if (mode !== "results") el.results.replaceChildren();
    el.results.hidden = mode !== "results";
}

function cancelSearch() {
    clearTimeout(state.searchTimer);
    state.searchSeq++;
}

/** Το q που στέλνεται, ή null αν δεν φτάνουν οι χαρακτήρες. */
function searchQuery() {
    const raw = el.search.value.trim();
    if (raw.length < SEARCH_MIN_CHARS) return null;
    const q = looksLikePhone(raw) ? normalizePhone(raw) : raw;
    return q === "" ? null : q;
}

function onSearchInput() {
    cancelSearch();
    setFieldError("client", "");
    const q = searchQuery();
    if (q === null) {
        renderSearch("idle");
        return;
    }
    renderSearch("searching");
    state.searchTimer = setTimeout(() => runSearch(q), SEARCH_DEBOUNCE_MS);
}

function fetchClients(q) {
    return apiFetch(`/api/clients?${new URLSearchParams({ q })}`);
}

async function runSearch(q) {
    const seq = ++state.searchSeq;
    try {
        const data = await fetchClients(q);
        if (seq !== state.searchSeq) return;
        renderResults(Array.isArray(data) ? data : []);
    } catch (err) {
        if (seq !== state.searchSeq || err instanceof UnauthorizedError) return;
        renderSearch("error", errorMessage(err, MSG_SEARCH_FAILED));
    }
}

function buildClientInfo(client) {
    const info = document.createElement("span");
    info.className = "client-info";

    const name = document.createElement("span");
    name.className = "client-name";
    name.textContent = str(client.fullName);

    const phone = document.createElement("span");
    phone.className = "client-phone";
    phone.textContent = str(client.phone);

    info.append(name, phone);
    return info;
}

function renderResults(clients) {
    if (clients.length === 0) {
        renderSearch("none");
        return;
    }
    const items = clients.map((c) => {
        const li = document.createElement("li");
        const button = document.createElement("button");
        button.type = "button";
        button.className = "client-option";
        button.append(buildClientInfo(c));
        button.addEventListener("click", () => selectClient(c));
        li.append(button);
        return li;
    });
    el.results.replaceChildren(...items);
    renderSearch("results");
}

function selectClient(client) {
    state.client = { id: client.id, fullName: str(client.fullName), phone: str(client.phone) };
    cancelSearch();
    closeNewClientForm();
    renderSearch("idle");
    setFieldError("client", "");

    el.selectedName.textContent = state.client.fullName;
    el.selectedPhone.textContent = state.client.phone;
    el.clientPicker.hidden = true;
    el.clientSelected.hidden = false;
    el.clientChange.focus();
}

function changeClient() {
    state.client = null;
    el.clientSelected.hidden = true;
    el.clientPicker.hidden = false;
    el.search.focus();
    onSearchInput(); // ξανατρέχει με ό,τι είχε γραφτεί
}

// ---- Νέα πελάτισσα ----

function openNewClientForm() {
    cancelSearch();
    renderSearch("idle");
    setFieldError("client", "");

    const raw = el.search.value.trim();
    el.newName.value = "";
    el.newPhone.value = "";
    if (raw !== "") {
        if (looksLikePhone(raw)) el.newPhone.value = raw;
        else el.newName.value = raw;
    }
    clearFieldErrors(["newName", "newPhone"]);
    el.newError.hidden = true;
    el.newError.textContent = "";
    setClientBusy(false);

    el.searchBlock.hidden = true;
    el.newForm.hidden = false;
    (el.newName.value === "" ? el.newName : el.newPhone).focus();
}

function closeNewClientForm() {
    el.newForm.hidden = true;
    el.searchBlock.hidden = false;
}

function showNewClientError(text) {
    el.newError.textContent = text;
    el.newError.hidden = text === "";
}

function postClient(body) {
    return apiFetch("/api/clients", { method: "POST", body });
}

/** «Προσθήκη πελάτισσας»: έλεγχοι, «Μήπως είναι αυτή;» με ίδιο τηλέφωνο, αλλιώς POST. */
async function saveNewClient() {
    if (state.clientBusy) return;
    showNewClientError("");

    const fullName = el.newName.value.trim();
    const phone = normalizePhone(el.newPhone.value);
    const nameErr = fullName === "" ? ERR.nameEmpty : fullName.length > NAME_MAX ? ERR.nameLong : "";
    const phoneErr = phone === "" ? ERR.phoneEmpty : phone.length > PHONE_MAX ? ERR.phoneLong : "";
    setFieldError("newName", nameErr);
    setFieldError("newPhone", phoneErr);
    if (nameErr !== "") {
        el.newName.focus();
        return;
    }
    if (phoneErr !== "") {
        el.newPhone.focus();
        return;
    }

    const session = state.session;
    setClientBusy(true);
    try {
        const found = await fetchClients(phone);
        if (session !== state.session) return;
        const matches = (Array.isArray(found) ? found : [])
            .filter((c) => normalizePhone(str(c.phone)) === phone);

        if (matches.length > 0) {
            openDupDialog({ fullName, phone }, matches);
            return;
        }

        const created = await postClient({ fullName, phone });
        if (session !== state.session) return;
        selectClient(created || {});
    } catch (err) {
        if (session !== state.session || err instanceof UnauthorizedError) return;
        showNewClientError(errorMessage(err, MSG_CLIENT_SAVE_FAILED));
    } finally {
        if (session === state.session) setClientBusy(false);
    }
}

// ---- Dialog «Μήπως είναι αυτή;» ----

function openDupDialog(pending, matches) {
    state.pendingClient = pending;
    const items = matches.map((c) => {
        const li = document.createElement("li");
        li.className = "dup-item";
        li.append(buildClientInfo(c));

        const pick = document.createElement("button");
        pick.type = "button";
        pick.className = "btn btn-secondary btn-small";
        pick.textContent = "Αυτή είναι";
        pick.addEventListener("click", () => {
            if (state.dupBusy) return;
            closeDupDialog();
            selectClient(c); // χωρίς POST
        });
        li.append(pick);
        return li;
    });
    el.dupList.replaceChildren(...items);
    el.dupError.textContent = "";
    el.dupError.hidden = true;
    setDupBusy(false);
    el.dupDialog.showModal();
    const first = el.dupList.querySelector("button");
    if (first) first.focus();
}

function closeDupDialog() {
    state.pendingClient = null;
    setDupBusy(false);
    if (el.dupDialog.open) el.dupDialog.close();
}

async function confirmNewClient() {
    const pending = state.pendingClient;
    if (!pending || state.dupBusy) return;
    const session = state.session;
    setDupBusy(true);
    try {
        const created = await postClient(pending);
        if (session !== state.session) return;
        closeDupDialog();
        selectClient(created || {});
    } catch (err) {
        if (session !== state.session || err instanceof UnauthorizedError) return;
        setDupBusy(false);
        el.dupError.textContent = errorMessage(err, MSG_CLIENT_SAVE_FAILED);
        el.dupError.hidden = false;
    }
}

// ---- Αποθήκευση ραντεβού ----

/** Έλεγχοι στον browser· επιστρέφει το σώμα του POST ή null (με μηνύματα δίπλα στα πεδία). */
function buildBody() {
    let valid = true;
    let firstInvalid = null;
    const fail = (key, text, focusTarget) => {
        setFieldError(key, text);
        valid = false;
        if (!firstInvalid) firstInvalid = focusTarget;
    };
    clearFieldErrors(["client", "services", "duration", "date", "time", "tech"]);

    if (!state.client || state.client.id === undefined || state.client.id === null) {
        fail("client", ERR.client, el.clientPicker.hidden ? el.clientChange : el.search);
    }

    const services = selectedServices();
    if (services.length === 0) {
        fail("services", ERR.services, el.servicesList.querySelector("input"));
    }

    const durationText = el.duration.value.trim();
    const duration = /^\d+$/.test(durationText) ? Number(durationText) : NaN;
    if (!(duration >= DURATION_MIN && duration <= DURATION_MAX)) {
        fail("duration", ERR.duration, el.duration);
    }

    if (state.date === "") fail("date", ERR.date, el.date);
    const time = timeValue();
    if (time === "") fail("time", ERR.time, el.hour.value === "" ? el.hour : el.minute);

    const tech = state.technicians.find((t) => String(t.id) === el.tech.value);
    if (!tech) fail("tech", ERR.tech, el.techSection.hidden ? null : el.tech);

    if (!valid) {
        if (firstInvalid) firstInvalid.focus();
        return null;
    }

    return Object.freeze({
        technicianId: tech.id,
        clientId: state.client.id,
        startAt: `${state.date}T${time}`,
        serviceIds: Object.freeze(services.map((s) => s.id)),
        durationMinutes: duration,
        confirmWarnings: false,
    });
}

function finishSaved(created, body) {
    const startAt = created && typeof created.startAt === "string" ? created.startAt : "";
    const ymd = /^\d{4}-\d{2}-\d{2}/.test(startAt) ? startAt.slice(0, 10) : body.startAt.slice(0, 10);
    stopAppointmentForm();
    callbacks.onSaved(ymd);
}

async function handleSubmit(event) {
    event.preventDefault();
    if (state.saveBusy || el.save.disabled) return;
    showFormError("");

    const body = buildBody();
    if (!body) return;

    const session = state.session;
    setSaveBusy(true);
    try {
        const created = await apiFetch("/api/appointments", { method: "POST", body });
        if (session !== state.session) return;
        finishSaved(created, body);
    } catch (err) {
        if (session !== state.session || err instanceof UnauthorizedError) return;
        setSaveBusy(false);
        if (err instanceof ApiError && err.status === 422) {
            openWarnDialog(body, err);
            return;
        }
        showFormError(errorMessage(err, MSG_SAVE_FAILED));
    }
}

// ---- Dialog «Είσαι σίγουρη;» (422) ----

function openWarnDialog(body, err) {
    state.pendingBody = body;
    el.warnDetail.textContent = errorMessage(err, MSG_WARNING_FALLBACK);
    setWarnBusy(false);
    el.warnDialog.showModal();
    el.warnNo.focus();
}

function closeWarnDialog() {
    state.pendingBody = null;
    setWarnBusy(false);
    if (el.warnDialog.open) el.warnDialog.close();
}

async function confirmWarnings() {
    const pending = state.pendingBody;
    if (!pending || state.warnBusy) return;
    // Ακριβώς το ίδιο σώμα, μόνο με confirmWarnings: true.
    const body = { ...pending, confirmWarnings: true };
    const session = state.session;
    setWarnBusy(true);
    setSaveBusy(true);
    try {
        const created = await apiFetch("/api/appointments", { method: "POST", body });
        if (session !== state.session) return;
        closeWarnDialog();
        finishSaved(created, body);
    } catch (err) {
        if (session !== state.session || err instanceof UnauthorizedError) return;
        closeWarnDialog();
        setSaveBusy(false);
        showFormError(errorMessage(err, MSG_SAVE_FAILED));
    }
}

// ---- Καθάρισμα ----

function resetForm(ctx) {
    state.context = {
        date: str(ctx.date),
        technicianId: ctx.technicianId === undefined || ctx.technicianId === null ? "" : String(ctx.technicianId),
        myTechnicianId: ctx.myTechnicianId === undefined ? null : ctx.myTechnicianId,
    };
    state.loaded = false;
    state.services = [];
    state.technicians = [];
    state.client = null;
    state.durationTouched = false;

    // Πελάτισσα
    el.search.value = "";
    renderSearch("idle");
    el.selectedName.textContent = "";
    el.selectedPhone.textContent = "";
    el.clientSelected.hidden = true;
    el.clientPicker.hidden = false;
    closeNewClientForm();
    el.newName.value = "";
    el.newPhone.value = "";
    showNewClientError("");

    // Υπηρεσίες & διάρκεια
    el.servicesList.replaceChildren();
    el.servicesList.hidden = true;
    el.servicesEmpty.hidden = true;
    el.duration.value = "";
    renderDurationReset();

    // Ημέρα & ώρα: η μέρα που έβλεπε στη λίστα
    setDate(fromYmd(state.context.date) ? state.context.date : toYmd(todayLocal()));
    el.hour.value = "";
    el.minute.value = "";

    // Τεχνήτρια
    el.tech.replaceChildren();
    el.techSection.hidden = true;

    clearFieldErrors(Object.keys(FIELD));
    showFormError("");
    setClientBusy(false);
    setSaveBusy(false);
}

// ---- Δημόσιο API του module ----

/** Ανοίγει καθαρή φόρμα. ctx: { date: "YYYY-MM-DD", technicianId: "" | id, myTechnicianId }. */
export function openAppointmentForm(ctx) {
    stopAppointmentForm();
    resetForm(ctx || {});
    loadOptions();
}

/** Φεύγοντας από την προβολή (Άκυρο, αποθήκευση, αποσύνδεση, 401): σταματά ό,τι εκκρεμεί. */
export function stopAppointmentForm() {
    state.session++;
    cancelSearch();
    closeDupDialog();
    closeWarnDialog();
    setClientBusy(false);
    setSaveBusy(false);
}

/** onSaved(ymd): μετά το 201, με την ημερομηνία του ραντεβού. onCancel(): «Άκυρο». */
export function initAppointmentForm({ onSaved, onCancel }) {
    callbacks = { onSaved, onCancel };

    el.form.addEventListener("submit", handleSubmit);
    el.cancel.addEventListener("click", () => {
        if (state.saveBusy) return;
        stopAppointmentForm();
        callbacks.onCancel();
    });

    // Πελάτισσα
    el.search.addEventListener("input", onSearchInput);
    el.search.addEventListener("keydown", (event) => {
        if (event.key === "Enter") event.preventDefault(); // όχι υποβολή της φόρμας
    });
    el.clientChange.addEventListener("click", changeClient);
    el.clientNew.addEventListener("click", openNewClientForm);
    el.newSave.addEventListener("click", saveNewClient);
    el.newCancel.addEventListener("click", () => {
        if (state.clientBusy) return;
        closeNewClientForm();
        el.search.focus();
    });
    for (const input of [el.newName, el.newPhone]) {
        input.addEventListener("keydown", (event) => {
            if (event.key === "Enter") {
                event.preventDefault();
                saveNewClient();
            }
        });
    }
    el.newName.addEventListener("input", () => setFieldError("newName", ""));
    el.newPhone.addEventListener("input", () => setFieldError("newPhone", ""));

    // Υπηρεσίες & διάρκεια
    el.optionsRetry.addEventListener("click", loadOptions);
    el.duration.addEventListener("input", () => {
        state.durationTouched = true;
        setFieldError("duration", "");
        renderDurationReset();
    });
    el.durationReset.addEventListener("click", resetDuration);

    // Ημέρα & ώρα
    enableDatePicker(el.date);
    el.date.addEventListener("change", () => {
        if (fromYmd(el.date.value)) {
            setDate(el.date.value);
            setFieldError("date", "");
        } else {
            setDate(state.date); // άδειο/άκυρο: επαναφορά
        }
    });
    fillTimeSelect(el.hour, 24, 1);
    fillTimeSelect(el.minute, 60, MINUTE_STEP);
    el.hour.addEventListener("change", () => setFieldError("time", ""));
    el.minute.addEventListener("change", () => setFieldError("time", ""));
    el.timeNow.addEventListener("click", setNow);

    // Τεχνήτρια
    el.tech.addEventListener("change", () => setFieldError("tech", ""));

    // Dialogs
    el.dupNew.addEventListener("click", confirmNewClient);
    el.dupBack.addEventListener("click", () => {
        if (!state.dupBusy) closeDupDialog();
    });
    el.dupDialog.addEventListener("cancel", (event) => {
        if (state.dupBusy) event.preventDefault();
        else state.pendingClient = null;
    });

    el.warnYes.addEventListener("click", confirmWarnings);
    el.warnNo.addEventListener("click", () => {
        if (!state.warnBusy) closeWarnDialog();
    });
    el.warnDialog.addEventListener("cancel", (event) => {
        if (state.warnBusy) event.preventDefault();
        else state.pendingBody = null;
    });
}
