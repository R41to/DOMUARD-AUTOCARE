// Vehicles: list, and a detail page with the PMS schedule and maintenance history.
import { get, del } from '../api.js';
import { auth } from '../auth.js';
import { html, setHtml, fmtDate, fmtDateTime, km, peso, label, badge, confirmDialog, toast, showError, debounce, STATUS_TEXT } from '../ui.js';

// 'Brake pad inspection - NEEDS_ATTENTION: thin' -> 'Brake pad inspection — Needs attention: thin'
const finding = (f) => f.replace(/ - (NEEDS_ATTENTION|NEEDS_REPLACEMENT|GOOD|NOT_APPLICABLE)/, (_, s) => ' — ' + STATUS_TEXT[s]);
import { openVehicleForm } from '../forms.js';

export async function renderList(root, _p, query) {
    setHtml(root, html`
      <div class="page-head">
        <div><h1>Vehicles</h1><p class="sub">Search by plate, make, model or VIN.</p></div>
        <button class="btn btn-primary" data-new><i class="bi bi-plus-lg me-1"></i>New vehicle</button>
      </div>
      <div class="panel">
        <div class="mb-3" role="search"><label class="visually-hidden" for="q">Search vehicles</label>
          <input class="form-control" id="q" type="search" placeholder="Search vehicles…" value="${query.q || ''}"></div>
        <div data-table></div>
      </div>`);
    const box = root.querySelector('[data-table]');
    const load = async (q) => {
        const list = await get('/api/vehicles', { q, customerId: query.customerId });
        setHtml(box, list.length ? html`
          <div class="table-responsive"><table class="table table-hover">
            <thead><tr><th>Plate</th><th>Vehicle</th><th class="d-none d-md-table-cell">Owner</th><th class="d-none d-lg-table-cell">Fuel · gearbox</th><th class="d-none d-sm-table-cell text-end">Odometer</th></tr></thead>
            <tbody>${list.map((v) => html`<tr class="row-link" data-href="#/vehicles/${v.id}">
              <td><a class="fw-bold" href="#/vehicles/${v.id}">${v.plateNumber}</a></td>
              <td>${v.year} ${v.make} ${v.model}${v.color ? html`<span class="text-body-secondary"> · ${v.color}</span>` : ''}</td>
              <td class="d-none d-md-table-cell"><a href="#/customers/${v.customerId}">${v.customerName}</a></td>
              <td class="d-none d-lg-table-cell">${label(v.fuelType)} · ${label(v.transmission)}</td>
              <td class="d-none d-sm-table-cell text-end">${km(v.odometerKm)}</td></tr>`)}</tbody>
          </table></div>` : html`<div class="empty">${q ? 'No vehicles match that search.' : 'No vehicles yet.'}</div>`);
    };
    box.addEventListener('click', (e) => { const tr = e.target.closest('tr[data-href]'); if (tr && !e.target.closest('a')) location.hash = tr.dataset.href; });
    root.querySelector('#q').addEventListener('input', debounce((e) => load(e.target.value.trim()).catch(showError)));
    root.querySelector('[data-new]').addEventListener('click', () => openVehicleForm(null, {}, (v) => { location.hash = `#/vehicles/${v.id}`; }).catch(showError));
    await load(query.q);
}

function scheduleHtml(s, packages) {
    const pkgId = (tier) => packages.find((p) => p.tier === tier)?.id;
    const rec = s.recommendedPackage;
    return html`
      <div class="panel">
        <div class="panel-title"><h2>Upcoming PMS</h2></div>
        <p class="small text-body-secondary mb-3">Current odometer ${km(s.currentOdometerKm)}.
          ${s.lastServiceAt ? html`Last service ${fmtDate(s.lastServiceAt)} at ${km(s.lastServiceOdometerKm)}.` : 'No completed service yet.'}
          A higher package also resets the lower ones.</p>
        <div class="row g-3">${s.tiers.map((t) => {
            const isRec = t.tier === rec;
            return html`<div class="col-md-4"><article class="pms-card${isRec ? ' recommended' : ''} st-border-${t.status}" aria-label="${t.packageName}: ${STATUS_TEXT[t.status]}${isRec ? ', recommended' : ''}">
              ${isRec ? html`<div class="rec-flag"><i class="bi bi-star-fill me-1" aria-hidden="true"></i>Recommended</div>` : ''}
              <div class="d-flex justify-content-between align-items-start gap-2">
                <h3 class="h5 mb-0">${t.packageName}</h3>${badge(t.status)}</div>
              <p class="small text-body-secondary mb-2">Every ${km(t.intervalKm)} or ${t.intervalMonths} months</p>
              <div class="due">${t.nextDueDate
                  ? html`<div class="small text-body-secondary">Next due</div><div class="fw-bold">${fmtDate(t.nextDueDate)}</div><div class="small">or at ${km(t.nextDueOdometerKm)}</div>`
                  : html`<div class="fw-semibold">No service on record</div>`}</div>
              <a class="btn btn-sm ${isRec ? 'btn-primary' : 'btn-outline-dark'} mt-3 w-100" href="#/book?vehicleId=${s.vehicleId}&packageId=${pkgId(t.tier)}">Book ${t.packageName}</a>
            </article></div>`;
        })}</div>
        ${s.upcomingAppointments.length ? html`<h3 class="h6 mt-4">Already booked</h3>
          <ul class="list-unstyled mb-0">${s.upcomingAppointments.map((a) => html`<li class="py-1">
            <a href="#/appointments/${a.id}">${fmtDateTime(a.scheduledAt)} · ${a.packageName}</a> ${badge(a.status)}</li>`)}</ul>` : ''}
      </div>`;
}

function historyHtml(entries) {
    return html`
      <div class="panel">
        <div class="panel-title"><h2>Service history</h2><span class="small text-body-secondary">${entries.length} completed</span></div>
        ${entries.length ? html`<ol class="timeline">${entries.map((e) => html`
          <li class="timeline-item">
            <div class="timeline-date">${fmtDate(e.completedAt)}<span>${km(e.odometerKm)}</span></div>
            <div class="timeline-body">
              <div class="d-flex flex-wrap justify-content-between gap-2">
                <a class="fw-bold" href="#/appointments/${e.appointmentId}">${e.packageName}</a>
                <div class="d-flex gap-2 align-items-center"><span class="money fw-semibold">${peso(e.total)}</span>${badge(e.paymentStatus)}</div>
              </div>
              <div class="small text-body-secondary">${e.mechanicName ? html`Mechanic: ${e.mechanicName}` : 'No mechanic recorded'}</div>
              <div class="small mt-2 d-flex flex-wrap gap-3">
                <span>${badge('GOOD')} ${e.goodCount}</span>
                <span>${badge('NEEDS_ATTENTION')} ${e.needsAttentionCount}</span>
                <span>${badge('NEEDS_REPLACEMENT')} ${e.needsReplacementCount}</span>
              </div>
              ${e.findings.length ? html`<div class="small mt-2"><strong>Findings</strong><ul class="mb-0">${e.findings.map((f) => html`<li>${finding(f)}</li>`)}</ul></div>` : ''}
              ${e.proceduresPerformed.length ? html`<div class="small mt-1"><strong>Work done</strong><ul class="mb-0">${e.proceduresPerformed.map((p) => html`<li>${p}</li>`)}</ul></div>` : ''}
            </div>
          </li>`)}</ol>` : html`<div class="empty">No completed services yet.</div>`}
      </div>`;
}

export async function renderDetail(root, { id }) {
    const [v, schedule, history, packages] = await Promise.all([
        get(`/api/vehicles/${id}`), get(`/api/vehicles/${id}/pms-schedule`), get(`/api/vehicles/${id}/history`), get('/api/packages')
    ]);
    const again = () => renderDetail(root, { id }).catch(showError);
    setHtml(root, html`
      <nav aria-label="breadcrumb"><ol class="breadcrumb"><li class="breadcrumb-item"><a href="#/vehicles">Vehicles</a></li><li class="breadcrumb-item active" aria-current="page">${v.plateNumber}</li></ol></nav>
      <div class="page-head">
        <div><h1>${v.plateNumber}</h1><p class="sub">${v.year} ${v.make} ${v.model} · owned by <a href="#/customers/${v.customerId}">${v.customerName}</a></p></div>
        <div class="d-flex gap-2 flex-wrap">
          <a class="btn btn-primary" href="#/book?vehicleId=${v.id}"><i class="bi bi-calendar-plus me-1"></i>Book PMS</a>
          <button class="btn btn-outline-dark" data-edit><i class="bi bi-pencil me-1"></i>Edit</button>
          ${auth.isAdmin ? html`<button class="btn btn-outline-danger" data-delete><i class="bi bi-trash me-1"></i>Delete</button>` : ''}
        </div>
      </div>
      <div class="row g-4">
        <div class="col-lg-4"><div class="panel">
          <h2 class="h5">Details</h2>
          <dl class="facts">
            <dt>Odometer</dt><dd>${km(v.odometerKm)}</dd>
            <dt>Fuel</dt><dd>${label(v.fuelType)}</dd>
            <dt>Gearbox</dt><dd>${label(v.transmission)}</dd>
            <dt>Color</dt><dd>${v.color || '—'}</dd>
            <dt>VIN</dt><dd class="text-break">${v.vin || '—'}</dd>
          </dl>
        </div></div>
        <div class="col-lg-8">${scheduleHtml(schedule, packages)}${historyHtml(history)}</div>
      </div>`);
    root.querySelector('[data-edit]').addEventListener('click', () => openVehicleForm(v, {}, again).catch(showError));
    root.querySelector('[data-delete]')?.addEventListener('click', async () => {
        if (!await confirmDialog({ title: `Delete ${v.plateNumber}?`, message: 'This cannot be undone. Vehicles with appointments cannot be deleted.', confirmLabel: 'Delete vehicle', danger: true })) return;
        try { await del(`/api/vehicles/${v.id}`); toast('Vehicle deleted'); location.hash = '#/vehicles'; } catch (err) { showError(err); }
    });
}
