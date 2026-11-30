// Who is signed in, and what they may do. Roles are re-read from the server (GET /api/users/me);
// the server enforces every rule anyway, this only decides what to show.
import { get, post, session } from './api.js';

export const auth = {
    me: null,
    get roles() { return new Set((this.me?.authorities || []).map((a) => a.authority || a)); },
    get isAdmin() { return this.roles.has('ROLE_ADMIN'); },
    get isStaff() { return this.roles.has('ROLE_STAFF') || this.isAdmin; },
    get signedIn() { return !!session.token; }
};

export async function login(email, password) {
    const res = await post('/api/auth/login', { email, password });
    session.set(res.token);
    await loadMe();
}

export async function loadMe() {
    auth.me = await get('/api/users/me');
    return auth.me;
}

export function logout() {
    session.clear();
    auth.me = null;
}
