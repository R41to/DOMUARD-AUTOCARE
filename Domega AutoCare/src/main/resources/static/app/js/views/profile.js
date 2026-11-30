// My profile: name and password.
import { put } from '../api.js';
import { auth, loadMe, logout } from '../auth.js';
import { html, setHtml, openForm, toast } from '../ui.js';

export async function render(root) {
    const me = await loadMe();
    const roles = (me.authorities || []).map((a) => (a.authority || a).replace('ROLE_', '').toLowerCase());
    const [first, ...rest] = (me.fullName || '').split(' ');
    setHtml(root, html`
      <div class="page-head"><div><h1>My profile</h1></div></div>
      <div class="row g-4"><div class="col-lg-6"><div class="panel">
        <dl class="facts mb-3">
          <dt>Name</dt><dd>${me.fullName}</dd>
          <dt>Email</dt><dd>${me.email}</dd>
          <dt>Access</dt><dd>${roles.map((r) => html`<span class="badge-role">${r}</span>`)}</dd>
        </dl>
        <div class="d-flex gap-2 flex-wrap">
          <button class="btn btn-outline-dark" data-name><i class="bi bi-pencil me-1"></i>Change name</button>
          <button class="btn btn-outline-dark" data-password><i class="bi bi-key me-1"></i>Change password</button>
          ${auth.isStaff ? '' : html`<a class="btn btn-primary" href="#/pending">Check shop access</a>`}
        </div>
      </div></div></div>`);
    root.querySelector('[data-name]').addEventListener('click', () => openForm({
        title: 'Change name', values: { firstName: first, lastName: rest.join(' ') },
        fields: [
            { name: 'firstName', label: 'First name', required: true, maxlength: 30, col: 'col-sm-6' },
            { name: 'lastName', label: 'Last name', required: true, maxlength: 30, col: 'col-sm-6' }
        ],
        onSubmit: async (data) => { await put('/api/users/me', data); toast('Name updated'); render(root); }
    }));
    root.querySelector('[data-password]').addEventListener('click', () => openForm({
        title: 'Change password', submitLabel: 'Change password',
        intro: "You'll be signed out on every device and asked to sign in with the new password.",
        fields: [
            { name: 'oldPassword', label: 'Current password', type: 'password', required: true, autocomplete: 'current-password' },
            { name: 'newPassword', label: 'New password', type: 'password', required: true, autocomplete: 'new-password', help: '5 to 30 characters.', minlength: 5, maxlength: 30 },
            { name: 'newPassword2', label: 'New password again', type: 'password', required: true, autocomplete: 'new-password' }
        ],
        onSubmit: async (data) => {
            await put('/api/users/me/password', data);
            logout();
            toast('Password changed. Sign in again.');
            location.hash = '#/login?email=' + encodeURIComponent(me.email);
        }
    }));
}
