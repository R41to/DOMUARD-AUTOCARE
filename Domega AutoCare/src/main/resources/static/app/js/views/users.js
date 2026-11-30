// Admin: who can use the system.
import { get, put, del } from '../api.js';
import { auth } from '../auth.js';
import { html, setHtml, confirmDialog, toast, showError } from '../ui.js';

const roleNames = (u) => (u.authorities || []).map((a) => a.authority || a);

export async function render(root) {
    const list = await get('/api/admin/users');
    const again = () => render(root).catch(showError);
    setHtml(root, html`
      <div class="page-head"><div><h1>Users</h1>
        <p class="sub">New sign-ups can't see shop data until you give them staff access. Changing a role signs that person out.</p></div></div>
      <div class="panel"><div class="table-responsive"><table class="table">
        <thead><tr><th>Name</th><th class="d-none d-md-table-cell">Email</th><th>Access</th><th></th></tr></thead>
        <tbody>${list.map((u) => {
            const roles = roleNames(u);
            const isAdmin = roles.includes('ROLE_ADMIN');
            const isStaff = roles.includes('ROLE_STAFF') || isAdmin;
            const isMe = u.id === auth.me.id;
            return html`<tr>
              <td class="fw-semibold">${u.fullName}${isMe ? html` <span class="badge-role">you</span>` : ''}<div class="small text-body-secondary d-md-none">${u.email}</div></td>
              <td class="d-none d-md-table-cell">${u.email}</td>
              <td>${isAdmin ? html`<span class="badge-status st-OVERDUE">Admin</span>` : isStaff ? html`<span class="badge-status st-SCHEDULED">Staff</span>` : html`<span class="badge-status st-PENDING">No access</span>`}</td>
              <td class="text-end text-nowrap">
                ${!isStaff ? html`<button class="btn btn-sm btn-primary" data-staff="${u.id}">Give staff access</button>` : ''}
                ${isStaff && !isAdmin ? html`<button class="btn btn-sm btn-outline-dark" data-admin="${u.id}">Make admin</button>` : ''}
                ${!isAdmin ? html`<button class="btn btn-sm btn-outline-danger" data-delete="${u.id}" aria-label="Delete ${u.fullName}"><i class="bi bi-trash"></i></button>` : ''}
              </td></tr>`;
        })}</tbody></table></div></div>`);

    const find = (id) => list.find((u) => String(u.id) === id);
    root.querySelectorAll('[data-staff]').forEach((b) => b.addEventListener('click', async () => {
        try { await put(`/api/admin/users/${b.dataset.staff}/role/staff`); toast('Staff access granted'); again(); } catch (err) { showError(err); }
    }));
    root.querySelectorAll('[data-admin]').forEach((b) => b.addEventListener('click', async () => {
        const u = find(b.dataset.admin);
        if (!await confirmDialog({ title: `Make ${u.fullName} an admin?`, message: 'Admins can change prices, mechanics and users, and delete records. This cannot be undone from the app.', confirmLabel: 'Make admin', danger: true })) return;
        try { await put(`/api/admin/users/${u.id}/role/admin`); toast(`${u.fullName} is now an admin`); again(); } catch (err) { showError(err); }
    }));
    root.querySelectorAll('[data-delete]').forEach((b) => b.addEventListener('click', async () => {
        const u = find(b.dataset.delete);
        if (!await confirmDialog({ title: `Delete ${u.fullName}?`, message: 'Their account is removed and they can no longer sign in. This cannot be undone.', confirmLabel: 'Delete user', danger: true })) return;
        try { await del(`/api/admin/users/${u.id}`); toast('User deleted'); again(); } catch (err) { showError(err); }
    }));
}
