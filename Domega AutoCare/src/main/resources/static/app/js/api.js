// Thin wrapper around fetch for the PMS API.
// The JWT lives in sessionStorage: it is cleared when the tab closes, and expires on the server after 1 hour.

const TOKEN_KEY = 'pms.token';

export const session = {
    get token() { return sessionStorage.getItem(TOKEN_KEY); },
    set(token) { sessionStorage.setItem(TOKEN_KEY, token); },
    clear() { sessionStorage.removeItem(TOKEN_KEY); }
};

export class ApiError extends Error {
    constructor(status, message, fieldErrors = {}) {
        super(message);
        this.status = status;
        this.fieldErrors = fieldErrors || {};
    }
}

let onUnauthorized = () => {};
/** Called when a signed-in request comes back 401 (expired or revoked token). */
export function setUnauthorizedHandler(fn) { onUnauthorized = fn; }

function buildUrl(path, query) {
    const url = new URL(path, location.origin);
    if (query) {
        Object.entries(query).forEach(([k, v]) => {
            if (v !== undefined && v !== null && v !== '') url.searchParams.set(k, v);
        });
    }
    return url;
}

export async function api(path, { method = 'GET', body, query } = {}) {
    const headers = { Accept: 'application/json' };
    const token = session.token;
    if (token) headers.Authorization = 'Bearer ' + token;
    if (body !== undefined) headers['Content-Type'] = 'application/json';

    let res;
    try {
        res = await fetch(buildUrl(path, query), {
            method, headers, body: body === undefined ? undefined : JSON.stringify(body)
        });
    } catch {
        throw new ApiError(0, "Can't reach the server. Is the app running?");
    }

    if (res.status === 204) return null;
    const text = await res.text();
    let data = null;
    if (text) {
        try { data = JSON.parse(text); } catch { data = null; }
    }

    if (!res.ok) {
        if (res.status === 401 && token) onUnauthorized();
        const message = (data && data.message) || res.statusText || 'Request failed';
        throw new ApiError(res.status, message, data && data.fieldErrors);
    }
    return data;
}

export const get = (path, query) => api(path, { query });
export const post = (path, body) => api(path, { method: 'POST', body: body ?? {} });
export const put = (path, body) => api(path, { method: 'PUT', body: body ?? {} });
export const del = (path) => api(path, { method: 'DELETE' });
