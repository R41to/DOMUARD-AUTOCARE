// Mechanics. Staff can view; admins add, edit, deactivate and delete.
import { get, post, put, del } from '../api.js';
import { auth } from '../auth.js';
import { html, setHtml, openForm, confirmDialog, toast, showError } from '../ui.js';

function editMechanic(m, done) {
    openForm({
        title: m ? `Edit ${m.fullName}` : 'New mechanic', submitLabel: m ? 'Save' : 'Add mechanic',
        values: m || { active: true },
        fields: [
            { name: 'firstName', label: 'First name', required: true, maxlength: 50, col: 'col-sm-6' },
            { name: 'lastName', label: 'Last name', required: true, maxlength: 50, col: 'col-sm-6' },
            { name: 'phone', label: 'Phone', type: 'tel', pattern: '[0-9+\\(\\)\\- ]{7,20}', message: 'Phone must be 7-20 digits.' },
            { name: 'active', label: 'Can be assigned', type: 'checkbox', help: 'Turn off instead of deleting someone with past jobs.' }
        ],
        onSubmit: async (data) => {
            if (m) await put(`/api/mechanics/${m.id}`, data); else await post('/api/mechanics', data);
            toast(m ? 'Mechanic saved' : 'Mechanic added'); done();
        }
    });
}

export async function render(root, _p, query) {
    const activeOnly = query.active === '1';
    const list = await get('/api/mechanics', { activeOnly });
    const again = () => render(root, _p, query).catch(showError);
    const admin = auth.isAdmin;
    setHtml(root, html`
      <div class="page-head">
        <div><h1>Mechanics</h1><p class="sub">${admin ? 'Add mechanics here, then assign them to appointments.' : 'Only admins can add or change mechanics.'}</p></div>
        ${admin ? html`<button class="btn btn-primary" data-new><i class="bi bi-person-plus me-1"></i>New mechanic</button>` : ''}
      </div>
      <div class="panel">
        <div class="form-check form-switch mb-3">
          <input class="form-check-input" type="checkbox" role="switch" id="activeOnly"${activeOnly ? html` checked` : ''}>
          <label class="form-check-label" for="activeOnly">Only show active mechanics</label></div>
        ${list.length ? html`<div class="table-responsive"><table class="table">
          <thead><tr><th>Name</th><th>Phone</th><th>Status</th><th></th></tr></thead>
          <tbody>${list.map((m) => html`<tr>
            <td class="fw-semibold">${m.fullName}</td><td>${m.phone || '—'}</td>
            <td>${m.active ? html`<span class="badge-status st-COMPLETED">Active</span>` : html`<span class="badge-status st-CANCELLED">Inactive</span>`}</td>
            <td class="text-end text-nowrap">
              <a class="btn btn-sm btn-outline-dark" href="#/appointments?mechanicId=${m.id}"><i class="bi bi-calendar3 me-1"></i>Jobs<span class="visually-hidden"> for ${m.fullName}</span></a>
              ${admin ? html`<button class="btn btn-sm btn-outline-dark" data-edit="${m.id}" aria-label="Edit ${m.fullName}"><i class="bi bi-pencil"></i></button>
              <button class="btn btn-sm btn-outline-danger" data-delete="${m.id}" aria-label="Delete ${m.fullName}"><i class="bi bi-trash"></i></button>` : ''}</td>
          </tr>`)}</tbody></table></div>` : html`<div class="empty">No mechanics yet.</div>`}
      </div>`);
    root.querySelector('#activeOnly').addEventListener('change', (e) => { location.hash = e.target.checked ? '#/mechanics?active=1' : '#/mechanics'; });
    root.querySelector('[data-new]')?.addEventListener('click', () => editMechanic(null, again));
    root.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => editMechanic(list.find((m) => String(m.id) === b.dataset.edit), again)));
    root.querySelectorAll('[data-delete]').forEach((b) => b.addEventListener('click', async () => {
        const m = list.find((x) => String(x.id) === b.dataset.delete);
        if (!await confirmDialog({ title: `Delete ${m.fullName}?`, message: 'Only mechanics with no appointment history can be deleted. Otherwise, mark them inactive.', confirmLabel: 'Delete', danger: true })) return;
        try { await del(`/api/mechanics/${m.id}`); toast('Mechanic deleted'); again(); } catch (err) { showError(err); }
    }));
}
