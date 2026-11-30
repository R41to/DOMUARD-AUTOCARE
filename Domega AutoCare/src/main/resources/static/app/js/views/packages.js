// Packages and their service items. Staff can read; admins edit prices, intervals and items.
import { get, post, put } from '../api.js';
import { auth } from '../auth.js';
import { html, setHtml, peso, km, label, openForm, enumOptions, toast, showError } from '../ui.js';

const TIERS = ['BASIC', 'STANDARD', 'FULL'];
const CATEGORIES = ['ENGINE', 'FLUIDS', 'BRAKES', 'TIRES_AND_WHEELS', 'ELECTRICAL', 'COOLING', 'TRANSMISSION',
    'FUEL_AND_IGNITION', 'SUSPENSION_AND_STEERING', 'AIR_CONDITIONING', 'GENERAL'];

function editPackage(p, done) {
    openForm({
        title: `Edit ${p.name}`, values: p, submitLabel: 'Save package',
        intro: 'New prices apply to new bookings. Existing appointments keep the price they were booked at.',
        fields: [
            { name: 'name', label: 'Name', required: true, maxlength: 80 },
            { name: 'description', label: 'Description', type: 'textarea', maxlength: 500 },
            { name: 'price', label: 'Price (₱)', type: 'number', required: true, min: 0, step: '0.01', col: 'col-sm-6' },
            { name: 'durationMinutes', label: 'Duration (minutes)', type: 'number', required: true, min: 15, max: 1440, col: 'col-sm-6', help: 'Used to stop double-booking a mechanic.' },
            { name: 'intervalKm', label: 'Due every (km)', type: 'number', required: true, min: 1, col: 'col-sm-6' },
            { name: 'intervalMonths', label: 'or every (months)', type: 'number', required: true, min: 1, col: 'col-sm-6' },
            { name: 'active', label: 'Offered to customers', type: 'checkbox' }
        ],
        onSubmit: async (data) => { await put(`/api/packages/${p.id}`, data); toast('Package saved'); done(); }
    });
}

function editItem(item, done) {
    openForm({
        title: item ? 'Edit service item' : 'New service item', submitLabel: item ? 'Save item' : 'Add item',
        values: item || { tier: 'BASIC', category: 'GENERAL', active: true, conditional: false, sortOrder: 100 },
        intro: 'An item belongs to the lowest package that includes it. Higher packages include it automatically.',
        fields: [
            { name: 'name', label: 'Name', required: true, maxlength: 120 },
            { name: 'category', label: 'Category', type: 'select', required: true, placeholderOption: false, options: enumOptions(CATEGORIES), col: 'col-sm-6' },
            { name: 'tier', label: 'Lowest package', type: 'select', required: true, placeholderOption: false, options: enumOptions(TIERS), col: 'col-sm-6' },
            { name: 'sortOrder', label: 'Sort order', type: 'number', required: true, min: 0, col: 'col-sm-6' },
            { name: 'conditional', label: 'Only "if due"', type: 'checkbox', help: 'e.g. spark plug replacement' },
            { name: 'active', label: 'Active', type: 'checkbox', help: 'Retire an item instead of deleting it, so history keeps pointing at it.' }
        ],
        onSubmit: async (data) => {
            if (item) await put(`/api/service-items/${item.id}`, data); else await post('/api/service-items', data);
            toast(item ? 'Item saved' : 'Item added'); done();
        }
    });
}

export async function render(root, _p, query) {
    const [packages, items] = await Promise.all([get('/api/packages'), get('/api/service-items')]);
    const again = () => render(root, _p, query).catch(showError);
    const tierFilter = query.tier || 'ALL';
    const shown = items.filter((i) => tierFilter === 'ALL' || i.tier === tierFilter);
    const admin = auth.isAdmin;

    setHtml(root, html`
      <div class="page-head"><div><h1>Packages</h1><p class="sub">Each package includes everything in the one before it.${admin ? '' : ' Only admins can change these.'}</p></div></div>
      <div class="row g-4 mb-4">${packages.map((p) => html`
        <div class="col-md-4"><div class="panel h-100 d-flex flex-column">
          <div class="d-flex justify-content-between align-items-start gap-2">
            <h2 class="h4 mb-1">${p.name}</h2>${p.active ? '' : html`<span class="badge-status st-CANCELLED">Not offered</span>`}</div>
          <div class="big-number my-2">${peso(p.price)}</div>
          <p class="small flex-grow-1">${p.description || ''}</p>
          <dl class="facts small mb-3">
            <dt>Due every</dt><dd>${km(p.intervalKm)} or ${p.intervalMonths} months</dd>
            <dt>Takes</dt><dd>about ${p.durationMinutes} min</dd>
            <dt>Checks</dt><dd>${p.itemCount} items</dd>
          </dl>
          ${admin ? html`<button class="btn btn-outline-dark btn-sm align-self-start" data-edit-pkg="${p.id}"><i class="bi bi-pencil me-1"></i>Edit package</button>` : ''}
        </div></div>`)}</div>

      <div class="panel">
        <div class="panel-title"><h2>Service items</h2>
          ${admin ? html`<button class="btn btn-secondary btn-sm" data-new-item><i class="bi bi-plus-lg me-1"></i>New item</button>` : ''}</div>
        <ul class="nav nav-pills mb-3 gap-1" role="tablist">
          ${['ALL', ...TIERS].map((t) => html`<li class="nav-item"><a class="nav-link${t === tierFilter ? ' active' : ''}" href="#/packages?tier=${t}">${t === 'ALL' ? 'All' : `Added in ${label(t)}`}</a></li>`)}
        </ul>
        <div class="table-responsive"><table class="table">
          <thead><tr><th>#</th><th>Item</th><th class="d-none d-md-table-cell">Category</th><th>From</th><th class="d-none d-sm-table-cell">Status</th>${admin ? html`<th></th>` : ''}</tr></thead>
          <tbody>${shown.map((i) => html`<tr class="${i.active ? '' : 'text-body-secondary'}">
            <td class="small">${i.sortOrder}</td>
            <td>${i.name}${i.conditional ? html` <span class="badge-role">if due</span>` : ''}</td>
            <td class="d-none d-md-table-cell small">${label(i.category)}</td>
            <td>${label(i.tier)}</td>
            <td class="d-none d-sm-table-cell">${i.active ? 'Active' : 'Retired'}</td>
            ${admin ? html`<td class="text-end"><button class="btn btn-sm btn-outline-dark" data-edit-item="${i.id}" aria-label="Edit ${i.name}"><i class="bi bi-pencil"></i></button></td>` : ''}</tr>`)}</tbody>
        </table></div>
      </div>`);

    root.querySelectorAll('[data-edit-pkg]').forEach((b) => b.addEventListener('click', () =>
        editPackage(packages.find((p) => String(p.id) === b.dataset.editPkg), again)));
    root.querySelectorAll('[data-edit-item]').forEach((b) => b.addEventListener('click', () =>
        editItem(items.find((i) => String(i.id) === b.dataset.editItem), again)));
    root.querySelector('[data-new-item]')?.addEventListener('click', () => editItem(null, again));
}
