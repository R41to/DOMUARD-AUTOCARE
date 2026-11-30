// Entry point: hash router, top bar, and sign-in gate.
import { setUnauthorizedHandler, session } from './api.js';
import { auth, loadMe, logout } from './auth.js';
import { html, setHtml, errorBlock, loading, toast } from './ui.js';

import * as authViews from './views/auth.js';
import * as dashboard from './views/dashboard.js';
import * as appointments from './views/appointments.js';
import * as appointment from './views/appointment.js';
import * as customers from './views/customers.js';
import * as vehicles from './views/vehicles.js';
import * as packages from './views/packages.js';
import * as mechanics from './views/mechanics.js';
import * as users from './views/users.js';
import * as profile from './views/profile.js';
import * as receipt from './views/receipt.js';

// access: 'public' (signed out), 'any' (signed in, any role), 'staff', 'admin'
const ROUTES = [
    { path: '/login', view: authViews.renderLogin, access: 'public', title: 'Sign in' },
    { path: '/register', view: authViews.renderRegister, access: 'public', title: 'Create account' },
    { path: '/pending', view: authViews.renderPending, access: 'any', title: 'Waiting for access' },
    { path: '/profile', view: profile.render, access: 'any', title: 'My profile' },
    { path: '/', view: dashboard.render, access: 'staff', title: 'Shop board', nav: 'board' },
    { path: '/appointments', view: appointments.renderList, access: 'staff', title: 'Appointments', nav: 'appointments' },
    { path: '/book', view: appointments.renderBook, access: 'staff', title: 'Book a PMS', nav: 'appointments' },
    { path: '/appointments/:id', view: appointment.render, access: 'staff', title: 'Appointment', nav: 'appointments' },
    { path: '/receipt/:id', view: receipt.render, access: 'staff', title: 'Receipt', nav: 'appointments' },
    { path: '/customers', view: customers.renderList, access: 'staff', title: 'Customers', nav: 'customers' },
    { path: '/customers/:id', view: customers.renderDetail, access: 'staff', title: 'Customer', nav: 'customers' },
    { path: '/vehicles', view: vehicles.renderList, access: 'staff', title: 'Vehicles', nav: 'vehicles' },
    { path: '/vehicles/:id', view: vehicles.renderDetail, access: 'staff', title: 'Vehicle', nav: 'vehicles' },
    { path: '/packages', view: packages.render, access: 'staff', title: 'Packages', nav: 'packages' },
    { path: '/mechanics', view: mechanics.render, access: 'staff', title: 'Mechanics', nav: 'mechanics' },
    { path: '/users', view: users.render, access: 'admin', title: 'Users', nav: 'users' }
];

const NAV = [
    { section: 'Shop' },
    { key: 'board', href: '#/', label: 'Board', icon: 'kanban' },
    { key: 'appointments', href: '#/appointments', label: 'Appointments', icon: 'calendar3' },
    { section: 'Records' },
    { key: 'customers', href: '#/customers', label: 'Customers', icon: 'people' },
    { key: 'vehicles', href: '#/vehicles', label: 'Vehicles', icon: 'car-front' },
    { section: 'Setup' },
    { key: 'packages', href: '#/packages', label: 'Packages', icon: 'box-seam' },
    { key: 'mechanics', href: '#/mechanics', label: 'Mechanics', icon: 'wrench-adjustable' },
    { key: 'users', href: '#/users', label: 'Users', icon: 'shield-lock', admin: true }
];

function parseHash() {
    const raw = location.hash.replace(/^#/, '') || '/';
    const [path, qs] = raw.split('?');
    return { path: path || '/', query: Object.fromEntries(new URLSearchParams(qs || '')) };
}

function match(path) {
    for (const r of ROUTES) {
        const keys = [];
        const re = new RegExp('^' + r.path.replace(/:[^/]+/g, (k) => { keys.push(k.slice(1)); return '([^/]+)'; }) + '/?$');
        const m = path.match(re);
        if (m) return { route: r, params: Object.fromEntries(keys.map((k, i) => [k, decodeURIComponent(m[i + 1])])) };
    }
    return null;
}

const NAV_NO_ACCESS = [
    { section: 'Account' },
    { key: 'pending', href: '#/pending', label: 'Shop access', icon: 'hourglass-split' }
];

function renderBar(active, bare = false) {
    const bar = document.getElementById('app-bar');
    const sidebar = document.getElementById('sidebar');
    const show = !!(auth.signedIn && auth.me) && !bare;
    const items = !show ? [] : auth.isStaff ? NAV.filter((n) => !n.admin || auth.isAdmin) : NAV_NO_ACCESS;
    sidebar.hidden = items.length === 0;
    document.getElementById('app-shell').classList.toggle('signed-in', items.length > 0);
    bar.hidden = items.length === 0;
    if (!show) return;
    setHtml(document.getElementById('nav-links'), items.map((n) => n.section
        ? html`<li class="nav-section" aria-hidden="true">${n.section}</li>`
        : html`<li class="nav-item"><a class="nav-link${n.key === active ? ' active' : ''}" href="${n.href}"${n.key === active ? html` aria-current="page"` : ''}>
            <i class="bi bi-${n.icon}" aria-hidden="true"></i>${n.label}</a></li>`));
    const name = auth.me.fullName || auth.me.email;
    document.querySelector('#nav-user .name').textContent = name;
    document.querySelector('#nav-user .role').textContent = auth.isAdmin ? 'Admin' : auth.isStaff ? 'Staff' : 'No shop access';
    document.querySelector('#nav-user .avatar').textContent = name.split(/\s+/).map((w) => w[0]).slice(0, 2).join('').toUpperCase();
    // close the slide-in menu after navigating on small screens
    bootstrap.Offcanvas.getInstance(sidebar)?.hide();
}

/* ---------- token expiry: sign out when the 1-hour JWT runs out, not on the next failed request ---------- */
function tokenExpiry(token) {
    try {
        const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
        return payload.exp ? payload.exp * 1000 : null;
    } catch { return null; }
}
let expiryTimer;
/** Returns false if the token has already expired (and the user was sent to sign-in). */
function watchExpiry() {
    clearTimeout(expiryTimer);
    const exp = session.token && tokenExpiry(session.token);
    if (!exp) return true;
    const expire = () => { if (!session.token) return; logout(); toast('Your session expired. Please sign in again.', 'error'); location.hash = '#/login?expired=1'; };
    if (exp <= Date.now()) { expire(); return false; }
    expiryTimer = setTimeout(expire, Math.min(exp - Date.now(), 2 ** 31 - 1));
    return true;
}
export { tokenExpiry };

let renderSeq = 0;
async function route() {
    const seq = ++renderSeq;
    const { path, query } = parseHash();
    const view = document.getElementById('view');
    const found = match(path);

    if (!found) { setHtml(view, html`<div class="panel"><h1 class="h3">Page not found</h1><a href="#/">Go to the board</a></div>`); return; }
    const { route: r, params } = found;

    if (r.access === 'public') {
        if (auth.signedIn) { location.hash = '#/'; return; }
    } else {
        if (!watchExpiry()) return;
        if (!auth.signedIn) { location.hash = '#/login'; return; }
        if (!auth.me) {
            try { await loadMe(); } catch { logout(); location.hash = '#/login'; return; }
        }
        if (r.access === 'staff' && !auth.isStaff) { if (path !== '/pending') { location.hash = '#/pending'; return; } }
        if (r.access === 'admin' && !auth.isAdmin) { setHtml(view, html`<div class="panel"><h1 class="h3">Admins only</h1><p>Ask the shop owner for admin access.</p></div>`); renderBar(r.nav); return; }
    }

    const bare = r.access === 'public' || r.path === '/pending';
    renderBar(r.nav, bare);
    view.classList.toggle('bare', bare);
    document.title = `${r.title} — Domega Shop`;
    loading(view);
    try {
        await r.view(view, params, query, () => seq === renderSeq);
    } catch (err) {
        if (seq === renderSeq) setHtml(view, errorBlock(err));
    }
    if (seq === renderSeq) { window.scrollTo(0, 0); view.focus({ preventScroll: true }); }
}

/** Re-render the current page (after a change). */
export const refresh = () => route();

setUnauthorizedHandler(() => {
    logout();
    toast('Your session ended. Please sign in again.', 'error');
    location.hash = '#/login?expired=1';
});

document.getElementById('btn-logout').addEventListener('click', () => {
    logout();
    location.hash = '#/login';
});

window.addEventListener('hashchange', route);
route();
