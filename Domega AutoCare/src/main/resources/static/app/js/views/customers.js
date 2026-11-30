// Customers: searchable list and detail with their vehicles.
import { get, del } from '../api.js';
import { auth } from '../auth.js';
import { html, setHtml, fmtDate, km, label, confirmDialog, toast, showError, debounce } from '../ui.js';
import { openCustomerForm, openVehicleForm } from '../forms.js';

export async function renderList(root, _p, query) {
    setHtml(root, html`
      <div class="page-head">
        <div><h1>Customers</h1><p class="sub">Search by name, email or phone.</p></div>
        <button class="btn btn-primary" data-new><i class="bi bi-person-plus me-1"></i>New customer</button>
      </div>
      <div class="panel">
        <div class="mb-3" role="search"><label class="visually-hidden" for="q">Search customers</label>
          <input class="form-control" id="q" type="search" placeholder="Search customers…" value="${query.q || ''}"></div>
        <div data-table></div>
      </div>`);
    const box = root.querySelector('[data-table]');
    const load = async (q) => {
        const list = await get('/api/customers', { q });
        setHtml(box, list.length ? html`
          <div class="table-responsive"><table class="table table-hover">
            <thead><tr><th>Name</th><th>Phone</th><th class="d-none d-md-table-cell">Email</th><th class="d-none d-lg-table-cell">Address</th><th class="d-none d-md-table-cell">Since</th></tr></thead>
            <tbody>${list.map((c) => html`<tr class="row-link" data-href="#/customers/${c.id}">
                <td><a href="#/customers/${c.id}" class="fw-semibold">${c.fullName}</a></td><td>${c.phone}</td>
                <td class="d-none d-md-table-cell">${c.email || '—'}</td><td class="d-none d-lg-table-cell">${c.address || '—'}</td>
                <td class="d-none d-md-table-cell">${fmtDate(c.createdAt)}</td></tr>`)}</tbody>
          </table></div>` : html`<div class="empty">${q ? 'No customers match that search.' : 'No customers yet. Add the first one.'}</div>`);
    };
    box.addEventListener('click', (e) => { const tr = e.target.closest('tr[data-href]'); if (tr && !e.target.closest('a')) location.hash = tr.dataset.href; });
    root.querySelector('#q').addEventListener('input', debounce((e) => load(e.target.value.trim()).catch(showError)));
    root.querySelector('[data-new]').addEventListener('click', () => openCustomerForm(null, (c) => { location.hash = `#/customers/${c.id}`; }));
    await load(query.q);
}

export async function renderDetail(root, { id }) {
    const [c, vehicles] = await Promise.all([get(`/api/customers/${id}`), get(`/api/customers/${id}/vehicles`)]);
    const again = () => renderDetail(root, { id }).catch(showError);
    setHtml(root, html`
      <nav aria-label="breadcrumb"><ol class="breadcrumb"><li class="breadcrumb-item"><a href="#/customers">Customers</a></li><li class="breadcrumb-item active" aria-current="page">${c.fullName}</li></ol></nav>
      <div class="page-head">
        <div><h1>${c.fullName}</h1><p class="sub">Customer since ${fmtDate(c.createdAt)}</p></div>
        <div class="d-flex gap-2 flex-wrap">
          <button class="btn btn-outline-dark" data-edit><i class="bi bi-pencil me-1"></i>Edit</button>
          ${auth.isAdmin ? html`<button class="btn btn-outline-danger" data-delete><i class="bi bi-trash me-1"></i>Delete</button>` : ''}
        </div>
      </div>
      <div class="row g-4">
        <div class="col-lg-4"><div class="panel">
          <h2 class="h5">Contact</h2>
          <dl class="facts">
            <dt>Phone</dt><dd><a href="tel:${c.phone}">${c.phone}</a></dd>
            <dt>Email</dt><dd>${c.email ? html`<a href="mailto:${c.email}">${c.email}</a>` : '—'}</dd>
            <dt>Address</dt><dd>${c.address || '—'}</dd>
          </dl>
        </div></div>
        <div class="col-lg-8"><div class="panel">
          <div class="panel-title"><h2>Vehicles</h2><button class="btn btn-secondary btn-sm" data-add-vehicle><i class="bi bi-plus-lg me-1"></i>Add vehicle</button></div>
          ${vehicles.length ? html`<div class="table-responsive"><table class="table">
            <thead><tr><th>Plate</th><th>Vehicle</th><th class="d-none d-sm-table-cell">Odometer</th><th></th></tr></thead>
            <tbody>${vehicles.map((v) => html`<tr>
              <td><a class="fw-bold" href="#/vehicles/${v.id}">${v.plateNumber}</a></td>
              <td>${v.year} ${v.make} ${v.model}<div class="small text-body-secondary">${label(v.fuelType)} · ${label(v.transmission)}</div></td>
              <td class="d-none d-sm-table-cell">${km(v.odometerKm)}</td>
              <td class="text-end"><a class="btn btn-sm btn-primary" href="#/book?vehicleId=${v.id}">Book PMS</a></td></tr>`)}</tbody>
          </table></div>` : html`<div class="empty">No vehicles yet.</div>`}
        </div></div>
      </div>`);
    root.querySelector('[data-edit]').addEventListener('click', () => openCustomerForm(c, again));
    root.querySelector('[data-add-vehicle]').addEventListener('click', () => openVehicleForm(null, { customerId: c.id }, again).catch(showError));
    root.querySelector('[data-delete]')?.addEventListener('click', async () => {
        if (!await confirmDialog({ title: `Delete ${c.fullName}?`, message: 'This cannot be undone. Customers who still have vehicles cannot be deleted.', confirmLabel: 'Delete customer', danger: true })) return;
        try { await del(`/api/customers/${c.id}`); toast('Customer deleted'); location.hash = '#/customers'; } catch (err) { showError(err); }
    });
}
