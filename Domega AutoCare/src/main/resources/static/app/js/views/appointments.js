// Appointment list with filters, and the booking page.
import { get, post } from '../api.js';
import { html, setHtml, fmtDateTime, peso, badge, label, toast, showError, nextHour, options } from '../ui.js';
import { explainInvalid } from '../ui.js';

const STATUSES = ['SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'];

export async function renderList(root, _p, query) {
    const [list, mechanics, vehicles] = await Promise.all([
        get('/api/appointments', { status: query.status, from: query.from, to: query.to, mechanicId: query.mechanicId, vehicleId: query.vehicleId }),
        get('/api/mechanics'),
        get('/api/vehicles')
    ]);
    setHtml(root, html`
      <div class="page-head">
        <div><h1>Appointments</h1><p class="sub">${list.length} found</p></div>
        <a class="btn btn-primary" href="#/book"><i class="bi bi-calendar-plus me-1"></i>Book a PMS</a>
      </div>
      <form class="panel mb-4" data-filters>
        <div class="row g-3 align-items-end">
          <div class="col-12 col-md-3"><label class="form-label" for="f-vehicle">Vehicle</label>
            <select class="form-select" id="f-vehicle" name="vehicleId"><option value="">Any</option>
              ${vehicles.map((v) => html`<option value="${v.id}"${String(v.id) === query.vehicleId ? html` selected` : ''}>${v.plateNumber} — ${v.make} ${v.model}</option>`)}</select></div>
          <div class="col-6 col-md-2"><label class="form-label" for="f-status">Status</label>
            <select class="form-select" id="f-status" name="status"><option value="">Any</option>
              ${STATUSES.map((s) => html`<option value="${s}"${s === query.status ? html` selected` : ''}>${label(s)}</option>`)}</select></div>
          <div class="col-6 col-md-2"><label class="form-label" for="f-mech">Mechanic</label>
            <select class="form-select" id="f-mech" name="mechanicId"><option value="">Any</option>
              ${mechanics.map((m) => html`<option value="${m.id}"${String(m.id) === query.mechanicId ? html` selected` : ''}>${m.fullName}</option>`)}</select></div>
          <div class="col-6 col-md-2"><label class="form-label" for="f-from">From</label>
            <input class="form-control" type="date" id="f-from" name="from" value="${query.from || ''}"></div>
          <div class="col-6 col-md-2"><label class="form-label" for="f-to">To</label>
            <input class="form-control" type="date" id="f-to" name="to" value="${query.to || ''}"></div>
          <div class="col-12 col-md d-flex gap-2">
            <button class="btn btn-secondary flex-grow-1" type="submit">Filter</button>
            <a class="btn btn-outline-dark" href="#/appointments" aria-label="Clear filters"><i class="bi bi-x-lg"></i></a></div>
        </div>
      </form>
      <div class="panel">
        ${list.length ? html`<div class="table-responsive"><table class="table table-hover">
          <thead><tr><th>When</th><th>Vehicle</th><th class="d-none d-md-table-cell">Customer</th><th>Package</th><th class="d-none d-lg-table-cell">Mechanic</th><th>Status</th><th class="d-none d-sm-table-cell text-end">Price</th></tr></thead>
          <tbody>${list.map((a) => html`<tr class="row-link" data-href="#/appointments/${a.id}">
            <td class="text-nowrap"><a href="#/appointments/${a.id}">${fmtDateTime(a.scheduledAt)}</a></td>
            <td><span class="fw-bold">${a.plateNumber}</span>${a.createdBy === 'website' ? html` <span class="badge-online" title="Booked by the customer on the website"><i class="bi bi-globe2"></i>Online</span>` : ''}<div class="small text-body-secondary">${a.vehicle}</div></td>
            <td class="d-none d-md-table-cell">${a.customerName}</td>
            <td>${a.packageName}</td>
            <td class="d-none d-lg-table-cell">${a.mechanicName || html`<span class="text-danger fw-semibold">Not assigned</span>`}</td>
            <td>${badge(a.status)}</td>
            <td class="d-none d-sm-table-cell text-end money">${peso(a.quotedPrice)}</td></tr>`)}</tbody>
        </table></div>` : html`<div class="empty">No appointments match these filters.</div>`}
      </div>`);
    root.querySelector('[data-filters]').addEventListener('submit', (e) => {
        e.preventDefault();
        const qs = new URLSearchParams([...new FormData(e.target)].filter(([, v]) => v));
        location.hash = '#/appointments' + (qs.toString() ? '?' + qs : '');
    });
    root.querySelector('tbody')?.addEventListener('click', (e) => { const tr = e.target.closest('tr[data-href]'); if (tr && !e.target.closest('a')) location.hash = tr.dataset.href; });
}

export async function renderBook(root, _p, query) {
    const [vehicles, packages, mechanics] = await Promise.all([get('/api/vehicles'), get('/api/packages'), get('/api/mechanics', { activeOnly: true })]);
    const active = packages.filter((p) => p.active);
    setHtml(root, html`
      <nav aria-label="breadcrumb"><ol class="breadcrumb"><li class="breadcrumb-item"><a href="#/appointments">Appointments</a></li><li class="breadcrumb-item active" aria-current="page">Book</li></ol></nav>
      <div class="page-head"><div><h1>Book a PMS</h1><p class="sub">The package price is locked in when you book.</p></div></div>
      <div class="row g-4"><div class="col-lg-8">
        <form class="panel" novalidate>
          <div class="alert alert-danger form-alert" role="alert" hidden></div>
          ${vehicles.length ? '' : html`<div class="alert alert-warning">No vehicles yet. <a href="#/customers">Add a customer and vehicle</a> first.</div>`}
          <div class="row g-3">
            <div class="col-12"><label class="form-label" for="vehicleId">Vehicle</label>
              <select class="form-select" id="vehicleId" name="vehicleId" required><option value="">Choose a vehicle…</option>
                ${vehicles.map((v) => html`<option value="${v.id}"${String(v.id) === query.vehicleId ? html` selected` : ''}>${v.plateNumber} — ${v.year} ${v.make} ${v.model} (${v.customerName})</option>`)}</select>
              <div class="invalid-feedback" data-err="vehicleId"></div><div class="form-text" data-due></div></div>
            <div class="col-12"><fieldset><legend class="form-label">Package</legend>
              <div class="row g-2">${active.map((p) => html`<div class="col-sm-4">
                <input class="btn-check" type="radio" name="packageId" id="pkg-${p.id}" value="${p.id}" required${String(p.id) === (query.packageId || String(active[0]?.id)) ? html` checked` : ''}>
                <label class="btn btn-outline-dark w-100 text-start p-3" for="pkg-${p.id}"><span class="d-block fw-bold">${p.name}</span>
                  <span class="money">${peso(p.price)}</span> <span class="small">· ${p.durationMinutes} min</span></label></div>`)}</div>
              <div class="invalid-feedback d-block" data-err="packageId"></div></fieldset></div>
            <div class="col-sm-6"><label class="form-label" for="scheduledAt">Date and time</label>
              <input class="form-control" type="datetime-local" id="scheduledAt" name="scheduledAt" required value="${nextHour()}">
              <div class="invalid-feedback" data-err="scheduledAt"></div></div>
            <div class="col-sm-6"><label class="form-label" for="mechanicId">Mechanic <span class="text-body-secondary fw-normal">(optional, can assign later)</span></label>
              <select class="form-select" id="mechanicId" name="mechanicId"><option value="">Assign later</option>
                ${mechanics.map((m) => html`<option value="${m.id}">${m.fullName}</option>`)}</select>
              <div class="invalid-feedback" data-err="mechanicId"></div></div>
            <div class="col-12"><label class="form-label" for="notes">Notes <span class="text-body-secondary fw-normal">(optional)</span></label>
              <textarea class="form-control" id="notes" name="notes" rows="2" maxlength="500" placeholder="e.g. customer mentioned a squeak when braking"></textarea></div>
          </div>
          <button class="btn btn-primary mt-4" type="submit"><i class="bi bi-calendar-check me-1"></i>Book appointment</button>
        </form>
      </div></div>`);

    const form = root.querySelector('form');
    const dueBox = root.querySelector('[data-due]');
    const showDue = async () => {
        const id = form.vehicleId.value;
        dueBox.textContent = '';
        if (!id) return;
        try {
            const s = await get(`/api/vehicles/${id}/pms-schedule`);
            if (s.recommendedPackage) {
                dueBox.textContent = `${label(s.recommendedPackage)} PMS is due for this vehicle.`;
                const p = active.find((x) => x.tier === s.recommendedPackage);
                if (p && !query.packageId) form.querySelector(`#pkg-${p.id}`).checked = true;
            } else dueBox.textContent = 'Nothing is overdue for this vehicle.';
            if (s.upcomingAppointments.length) dueBox.textContent += ` Already booked: ${s.upcomingAppointments.map((a) => fmtDateTime(a.scheduledAt)).join(', ')}.`;
        } catch { /* hint only */ }
    };
    form.vehicleId.addEventListener('change', showDue);
    showDue();

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!explainInvalid(form)) return;
        const btn = form.querySelector('[type=submit]');
        btn.disabled = true;
        const body = {
            vehicleId: Number(form.vehicleId.value),
            packageId: Number(form.packageId.value),
            mechanicId: form.mechanicId.value ? Number(form.mechanicId.value) : null,
            scheduledAt: form.scheduledAt.value,
            notes: form.notes.value.trim() || null
        };
        try {
            const a = await post('/api/appointments', body);
            toast('Appointment booked');
            location.hash = `#/appointments/${a.id}`;
        } catch (err) {
            form.querySelectorAll('.is-invalid').forEach((el) => el.classList.remove('is-invalid'));
            Object.entries(err.fieldErrors || {}).forEach(([n, m]) => {
                const slot = form.querySelector(`[data-err="${n}"]`); if (slot) { slot.textContent = m; form.elements[n]?.classList?.add('is-invalid'); }
            });
            const box = form.querySelector('.form-alert'); box.textContent = err.message; box.hidden = false;
            box.scrollIntoView({ block: 'center' });
        } finally { btn.disabled = false; }
    });
}
