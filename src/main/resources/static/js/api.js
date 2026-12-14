// Κοινά helpers για επικοινωνία με το backend (ίδιο origin, σχετικά URL).

const TOKEN_KEY = "token";

// ---- Αποθήκευση token (localStorage μπορεί να πετάξει: private mode, quota, κ.λπ.) ----

export function getToken() {
    try {
        return localStorage.getItem(TOKEN_KEY);
    } catch {
        return null;
    }
}

export function setToken(token) {
    try {
        localStorage.setItem(TOKEN_KEY, token);
    } catch {
        // Χωρίς αποθήκευση: η σύνδεση δεν θα επιβιώσει μετά από ανανέωση.
    }
}

export function clearToken() {
    try {
        localStorage.removeItem(TOKEN_KEY);
    } catch {
        // αγνοείται
    }
}

// ---- Σφάλματα ----

/** Ο server απάντησε 401 σε προστατευμένο endpoint: το token σβήστηκε. */
export class UnauthorizedError extends Error {
    constructor() {
        super("Unauthorized");
        this.name = "UnauthorizedError";
    }
}

/** Ο server απάντησε με μη-2xx (εκτός 401). Το problem είναι το ProblemDetail JSON αν υπάρχει. */
export class ApiError extends Error {
    constructor(status, problem) {
        super(`HTTP ${status}`);
        this.name = "ApiError";
        this.status = status;
        this.problem = problem;
    }
}

/** Αποτυχία δικτύου (server κάτω, χωρίς σύνδεση κ.λπ.). */
export class NetworkError extends Error {
    constructor() {
        super("Network error");
        this.name = "NetworkError";
    }
}

// ---- Χειρισμός 401 ----

let unauthorizedHandler = () => {};

/** Η εφαρμογή ορίζει τι γίνεται όταν λήξει/ακυρωθεί το token (π.χ. εμφάνιση login). */
export function onUnauthorized(handler) {
    unauthorizedHandler = handler;
}

// ---- Fetch ----

async function readBody(response) {
    if (response.status === 204) return null;
    const type = response.headers.get("Content-Type") || "";
    if (!type.includes("json")) return null;
    try {
        return await response.json();
    } catch {
        return null;
    }
}

async function rawFetch(path, options) {
    try {
        return await fetch(path, options);
    } catch {
        throw new NetworkError();
    }
}

/**
 * Fetch για προστατευμένα endpoints.
 * - Προσθέτει "Authorization: Bearer <token>".
 * - Αν το body είναι απλό object, το στέλνει ως JSON.
 * - 2xx → επιστρέφει το JSON (ή null).
 * - 401 → σβήνει το token, καλεί τον unauthorized handler, πετάει UnauthorizedError.
 * - Άλλο σφάλμα → ApiError / NetworkError.
 */
export async function apiFetch(path, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set("Accept", "application/json");

    const token = getToken();
    if (token) headers.set("Authorization", `Bearer ${token}`);

    let body = options.body;
    if (body !== undefined && body !== null && typeof body === "object"
        && !(body instanceof FormData) && !(body instanceof Blob)) {
        headers.set("Content-Type", "application/json");
        body = JSON.stringify(body);
    }

    const response = await rawFetch(path, { ...options, headers, body });

    if (response.status === 401) {
        clearToken();
        unauthorizedHandler();
        throw new UnauthorizedError();
    }

    const data = await readBody(response);
    if (!response.ok) throw new ApiError(response.status, data);
    return data;
}

// ---- Auth endpoints ----

/**
 * POST /api/auth/login. Δεν περνάει από apiFetch, γιατί εδώ το 401
 * σημαίνει «λάθος στοιχεία», όχι «έληξε η σύνδεση».
 * Επιστρέφει το token ή πετάει ApiError / NetworkError.
 */
export async function login(username, password) {
    const response = await rawFetch("/api/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json", "Accept": "application/json" },
        body: JSON.stringify({ username, password }),
    });

    const data = await readBody(response);
    if (!response.ok) throw new ApiError(response.status, data);
    if (!data || typeof data.token !== "string" || data.token === "") {
        throw new ApiError(response.status, null);
    }
    return data.token;
}

/** GET /api/auth/me → { username, technicianId, shopId } */
export function fetchMe() {
    return apiFetch("/api/auth/me");
}
