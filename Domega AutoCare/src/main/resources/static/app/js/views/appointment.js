// One appointment, start to finish:
// SCHEDULED (edit, assign mechanic, check in) -> IN_PROGRESS (checklist, procedures, complete) -> COMPLETED (payments, receipts).
import { get, post, put, del } from '../api.js';
import { html, raw, setHtml, fmtDateTime, peso, km, label, badge, openForm, confirmDialog, toast, showError,
         toLocalInput, options, enumOptions, STATUS_TEXT } from '../ui.js';

const INSPECT = ['GOOD', 'NEEDS_ATTENTION', 'NEEDS_REPLACEMENT', 'NOT_APPLICABLE'];
const INSPECT_SHORT = { GOOD: 'Good', NEEDS_ATTENTION: 'Attention', NEEDS_REPLACEMENT: 'Replace', NOT_APPLICABLE: 'N/A' };
const METHODS = ['CASH', 'GCASH', 'MAYA', 'CARD', 'BANK_TRANSFER'];

function stepper(a, checklist, billing) {
    const inspected = checklist.length > 0 && checklist.every((c) => c.status !== 'PENDING');
    const paid = billing?.paymentStatus === 'PAID';
    const steps = [
        ['Booked', true],
        ['Checked in', !!a.startedAt],
        ['Inspected', inspected],
        ['Completed', a.status === 'COMPLETED'],
        ['Paid', paid]
    ];
    if (a.status === 'CANCELLED') return html`<div class="alert alert-secondary border-2 border-dark"><strong>Cancelled.</strong> ${a.cancelReason || 'No reason given.'}</div>`;
    const firstOpen = steps.findIndex(([, done]) => !done);
    return html`<ol class="stepper" aria-label="Progress">${steps.map(([name, done], i) =>
        html`<li class="${done ? 'done' : i === firstOpen ? 'now' : ''}"${i === firstOpen ? raw(' aria-current="step"') : ''}>${name}</li>`)}</ol>`;
}

function summaryPanel(a) {
    return html`<div class="panel">
      <h2 class="h5">Booking</h2>
      <dl class="facts">
        <dt>Customer</dt><dd><a href="#/customers/${a.customerId}">${a.customerName}</a></dd>
        <dt>Vehicle</dt><dd><a href="#/vehicles/${a.vehicleId}">${a.plateNumber}</a> · ${a.vehicle}</dd>
        <dt>Package</dt><dd>${a.packageName}</dd>
        <dt>Price</dt><dd><span class="money">${peso(a.quotedPrice)}</span> <span class="small text-body-secondary">(locked at booking)</span></dd>
        <dt>Scheduled</dt><dd>${fmtDateTime(a.scheduledAt)}</dd>
        <dt>Mechanic</dt><dd>${a.mechanicName || html`<span class="text-danger fw-semibold">Not assigned</span>`}</dd>
        ${a.startedAt ? html`<dt>Checked in</dt><dd>${fmtDateTime(a.startedAt)} at ${km(a.odometerKm)}</dd>` : ''}
        ${a.completedAt ? html`<dt>Completed</dt><dd>${fmtDateTime(a.completedAt)}</dd>` : ''}
        <dt>Booked by</dt><dd>${a.createdBy === 'website' ? html`<span class="badge-online"><i class="bi bi-globe2"></i>Online</span> customer, on the website` : (a.createdBy || '—')}</dd>
        ${a.notes ? html`<dt>Notes</dt><dd>${a.notes}</dd>` : ''}
      </dl>
    </div>`;
}

function checklistPanel(a, checklist) {
    if (!checklist.length) return html`<div class="panel"><div class="panel-title"><h2>Inspection checklist</h2></div>
        <div class="empty">${a.status === 'SCHEDULED' ? 'The checklist is created when the vehicle is checked in.' : 'No checklist for this appointment.'}</div></div>`;
    const editable = a.status === 'IN_PROGRESS';
    const done = checklist.filter((c) => c.status !== 'PENDING').length;
    const pct = Math.round((done / checklist.length) * 100);
    const groups = {};
    checklist.forEach((c) => { (groups[c.category] ||= []).push(c); });
    return html`<div class="panel" data-checklist>
      <div class="panel-title"><h2>Inspection checklist</h2>
        <span class="fw-semibold"><span data-done>${done}</span> of ${checklist.length} checked</span></div>
      <div class="progress mb-3" role="progressbar" aria-label="Checklist progress" aria-valuenow="${pct}" aria-valuemin="0" aria-valuemax="100"><div class="progress-bar" style="width: ${pct}%"></div></div>
      ${editable ? html`<div class="d-flex flex-wrap gap-2 mb-2">
          <button class="btn btn-sm btn-outline-dark" type="button" data-all-good>Mark every pending item Good</button>
          <span class="small text-body-secondary align-self-center">Then change only the ones that aren't.</span></div>` : ''}
      ${Object.entries(groups).map(([cat, rows]) => html`
        <h3 class="checklist-cat">${label(cat)}</h3>
        ${rows.map((c) => html`<div class="check-row" data-row="${c.id}" data-orig="${c.status}" data-orig-remarks="${c.remarks || ''}">
          <div><span class="fw-semibold">${c.itemName}</span>${c.conditional ? html` <span class="badge-role">if due</span>` : ''}
            ${!editable ? html` ${badge(c.status)}` : ''}</div>
          ${editable ? html`<div class="seg" role="radiogroup" aria-label="${c.itemName}">
            ${INSPECT.map((s) => html`<input type="radio" id="r${c.id}-${s}" name="r${c.id}" value="${s}"${c.status === s ? raw(' checked') : ''}>
              <label for="r${c.id}-${s}" title="${STATUS_TEXT[s]}">${INSPECT_SHORT[s]}</label>`)}
          </div>
          <input class="form-control form-control-sm remarks" placeholder="Remarks (optional)" maxlength="500" value="${c.remarks || ''}" aria-label="Remarks for ${c.itemName}">`
          : c.remarks ? html`<div class="small text-body-secondary remarks">${c.remarks}</div>` : ''}
        </div>`)}`)}
      ${editable ? html`<div class="d-flex flex-wrap gap-2 align-items-center checklist-save">
          <button class="btn btn-primary" type="button" data-save-checklist disabled>Save checklist</button>
          <span class="small" data-unsaved></span></div>` : ''}
    </div>`;
}

function proceduresPanel(a, procedures) {
    const editable = a.status === 'IN_PROGRESS';
    const extra = procedures.reduce((s, p) => s + Number(p.additionalCost || 0), 0);
    return html`<div class="panel">
      <div class="panel-title"><h2>Work done</h2>
        ${editable ? html`<button class="btn btn-secondary btn-sm" data-add-proc><i class="bi bi-plus-lg me-1"></i>Record procedure</button>` : ''}</div>
      ${procedures.length ? html`<div class="table-responsive"><table class="table">
        <thead><tr><th>Procedure</th><th class="d-none d-md-table-cell">By</th><th class="text-end">Extra charge</th>${editable ? html`<th></th>` : ''}</tr></thead>
        <tbody>${procedures.map((p) => html`<tr>
          <td>${p.description}${p.serviceItemName ? html`<div class="small text-body-secondary">${p.serviceItemName}</div>` : ''}</td>
          <td class="d-none d-md-table-cell small">${p.recordedBy}<br>${fmtDateTime(p.recordedAt)}</td>
          <td class="text-end money">${Number(p.additionalCost) ? peso(p.additionalCost) : '—'}</td>
          ${editable ? html`<td class="text-end"><button class="btn btn-sm btn-outline-danger" data-del-proc="${p.id}" aria-label="Remove ${p.description}"><i class="bi bi-trash"></i></button></td>` : ''}</tr>`)}
        </tbody>
        <tfoot><tr><th colspan="2" class="d-none d-md-table-cell">Extra charges</th><th class="d-md-none">Extra charges</th><th class="text-end money">${peso(extra)}</th>${editable ? html`<th></th>` : ''}</tr></tfoot>
      </table></div>` : html`<div class="empty">${editable ? 'Nothing recorded yet. Add each job as it\'s done, with any parts beyond the package as an extra charge.' : 'No procedures recorded.'}</div>`}
    </div>`;
}

function billingPanel(a, billing, payments) {
    if (a.status === 'CANCELLED') return '';
    const canPay = a.status === 'COMPLETED' && billing && Number(billing.balance) > 0;
    return html`<div class="panel">
      <div class="panel-title"><h2>Billing</h2>${billing ? badge(billing.paymentStatus) : ''}</div>
      ${billing ? html`<dl class="facts mb-3">
        <dt>Package</dt><dd class="money">${peso(billing.packagePrice)}</dd>
        <dt>Extra charges</dt><dd class="money">${peso(billing.additionalCharges)}</dd>
        <dt>Total</dt><dd class="money fw-bold">${peso(billing.total)}</dd>
        <dt>Paid</dt><dd class="money">${peso(billing.totalPaid)}</dd>
        <dt>Balance</dt><dd class="money big-number">${peso(billing.balance)}</dd>
      </dl>` : ''}
      ${canPay ? html`<button class="btn btn-primary w-100 mb-3" data-pay><i class="bi bi-cash-coin me-1"></i>Record payment</button>`
        : a.status !== 'COMPLETED' ? html`<p class="small text-body-secondary">Payments open once the service is completed.</p>` : ''}
      ${payments.length ? html`<h3 class="h6">Payments</h3><ul class="list-unstyled mb-0">${payments.map((p) => html`<li class="d-flex justify-content-between gap-2 py-2 border-top">
          <div><span class="fw-semibold money">${peso(p.amount)}</span> · ${label(p.method)}<div class="small text-body-secondary">${fmtDateTime(p.paidAt)} · ${p.receiptNumber}</div></div>
          <a class="btn btn-sm btn-outline-dark align-self-center" href="#/receipt/${p.id}"><i class="bi bi-receipt me-1"></i>Receipt</a></li>`)}</ul>` : ''}
    </div>`;
}

function actionsHtml(a) {
    const b = [];
    if (a.status === 'SCHEDULED') {
        b.push(html`<button class="btn btn-primary" data-act="start"><i class="bi bi-box-arrow-in-right me-1"></i>Check in</button>`);
        b.push(html`<button class="btn btn-outline-dark" data-act="edit"><i class="bi bi-pencil me-1"></i>Reschedule / edit</button>`);
    }
    if (a.status === 'IN_PROGRESS') b.push(html`<button class="btn btn-primary" data-act="complete"><i class="bi bi-check2-circle me-1"></i>Complete service</button>`);
    if (a.status === 'SCHEDULED' || a.status === 'IN_PROGRESS') {
        b.push(html`<button class="btn btn-outline-dark" data-act="assign"><i class="bi bi-person-gear me-1"></i>${a.mechanicId ? 'Change mechanic' : 'Assign mechanic'}</button>`);
        b.push(html`<button class="btn btn-outline-danger" data-act="cancel"><i class="bi bi-x-circle me-1"></i>Cancel</button>`);
    }
    return b;
}

export async function render(root, { id }) {
    const a = await get(`/api/appointments/${id}`);
    const started = a.status === 'IN_PROGRESS' || a.status === 'COMPLETED' || !!a.startedAt;
    const [checklist, procedures, payments] = await Promise.all([
        started ? get(`/api/appointments/${id}/checklist`) : [],
        started ? get(`/api/appointments/${id}/procedures`) : [],
        a.status === 'COMPLETED' ? get(`/api/appointments/${id}/payments`) : []
    ]);
    const billing = a.billing;
    const again = () => render(root, { id }).catch(showError);

    setHtml(root, html`
      <nav aria-label="breadcrumb"><ol class="breadcrumb"><li class="breadcrumb-item"><a href="#/appointments">Appointments</a></li><li class="breadcrumb-item active" aria-current="page">#${a.id}</li></ol></nav>
      <div class="page-head">
        <div><h1>${a.plateNumber} · ${a.packageName}</h1><p class="sub">${fmtDateTime(a.scheduledAt)} · ${a.customerName} ${badge(a.status)}${a.createdBy === 'website' ? html` <span class="badge-online"><i class="bi bi-globe2"></i>Online</span>` : ''}</p></div>
        <div class="d-flex gap-2 flex-wrap">${actionsHtml(a)}</div>
      </div>
      ${stepper(a, checklist, billing)}
      <div class="row g-4">
        <div class="col-lg-8">${checklistPanel(a, checklist)}${started ? proceduresPanel(a, procedures) : ''}</div>
        <div class="col-lg-4">${billingPanel(a, billing, payments)}${summaryPanel(a)}</div>
      </div>`);

    /* ---------- lifecycle actions ---------- */
    const act = (name, fn) => root.querySelectorAll(`[data-act="${name}"]`).forEach((btn) => btn.addEventListener('click', fn));

    act('start', async () => {
        if (!a.mechanicId) { toast('Assign a mechanic before checking in.', 'error'); return; }
        const v = await get(`/api/vehicles/${a.vehicleId}`).catch(() => null);
        openForm({
            title: `Check in ${a.plateNumber}`, submitLabel: 'Check in and start',
            intro: 'Recording the odometer starts the service and creates the inspection checklist.',
            values: { odometerKm: v?.odometerKm ?? '' },
            fields: [{ name: 'odometerKm', label: 'Odometer now (km)', type: 'number', required: true, min: v?.odometerKm ?? 0,
                help: v ? `Last reading: ${km(v.odometerKm)}. It can't go lower.` : '' }],
            onSubmit: async (d) => { await post(`/api/appointments/${id}/start`, d); toast('Checked in. Checklist ready.'); again(); }
        });
    });

    act('edit', async () => {
        const packages = (await get('/api/packages')).filter((p) => p.active || p.id === a.packageId);
        openForm({
            title: 'Reschedule or change package', submitLabel: 'Save',
            intro: 'Changing the package re-quotes the price at the current rate.',
            values: { packageId: a.packageId, scheduledAt: toLocalInput(a.scheduledAt), notes: a.notes },
            fields: [
                { name: 'packageId', label: 'Package', type: 'select', required: true, cast: 'int', placeholderOption: false,
                  options: options(packages, 'id', (p) => `${p.name} — ${peso(p.price)}`) },
                { name: 'scheduledAt', label: 'Date and time', type: 'datetime-local', required: true },
                { name: 'notes', label: 'Notes', type: 'textarea', maxlength: 500 }
            ],
            onSubmit: async (d) => { await put(`/api/appointments/${id}`, d); toast('Appointment updated'); again(); }
        });
    });

    act('assign', async () => {
        const mechanics = await get('/api/mechanics', { activeOnly: true });
        openForm({
            title: 'Assign a mechanic', submitLabel: 'Assign',
            intro: "A mechanic can't be booked on two jobs at the same time.",
            values: { mechanicId: a.mechanicId },
            fields: [{ name: 'mechanicId', label: 'Mechanic', type: 'select', required: true, cast: 'int', options: options(mechanics, 'id', (m) => m.fullName) }],
            onSubmit: async (d) => { await put(`/api/appointments/${id}/mechanic`, d); toast('Mechanic assigned'); again(); }
        });
    });

    act('complete', async () => {
        const pending = checklist.filter((c) => c.status === 'PENDING').length;
        if (pending) { toast(`${pending} checklist item(s) are still pending. Save the checklist first.`, 'error'); root.querySelector('[data-checklist]')?.scrollIntoView({ block: 'start' }); return; }
        if (!await confirmDialog({ title: 'Complete this service?', message: 'The checklist and work done are locked after this, and payments open.', confirmLabel: 'Complete service' })) return;
        try { await post(`/api/appointments/${id}/complete`); toast('Service completed'); again(); } catch (err) { showError(err); }
    });

    act('cancel', () => openForm({
        title: 'Cancel appointment', submitLabel: 'Cancel appointment',
        intro: 'This cannot be undone.',
        fields: [{ name: 'reason', label: 'Reason', maxlength: 255, placeholder: 'e.g. customer rescheduled by phone' }],
        onSubmit: async (d) => { await post(`/api/appointments/${id}/cancel`, d); toast('Appointment cancelled'); again(); }
    }));

    /* ---------- checklist ---------- */
    const panel = root.querySelector('[data-checklist]');
    const saveBtn = root.querySelector('[data-save-checklist]');
    if (panel && saveBtn) {
        const rowState = (row) => ({
            id: Number(row.dataset.row),
            status: row.querySelector('input[type=radio]:checked')?.value || 'PENDING',
            remarks: row.querySelector('.remarks').value.trim()
        });
        const changed = () => [...panel.querySelectorAll('.check-row')].filter((row) => {
            const s = rowState(row);
            return s.status !== row.dataset.orig || s.remarks !== row.dataset.origRemarks;
        });
        const update = () => {
            const rows = changed();
            panel.querySelectorAll('.check-row').forEach((r) => r.classList.toggle('dirty', rows.includes(r)));
            saveBtn.disabled = rows.length === 0;
            root.querySelector('[data-unsaved]').textContent = rows.length ? `${rows.length} unsaved change(s)` : '';
            const all = [...panel.querySelectorAll('.check-row')];
            panel.querySelector('[data-done]').textContent = all.filter((r) => rowState(r).status !== 'PENDING').length;
        };
        panel.addEventListener('change', update);
        panel.addEventListener('input', update);
        root.querySelector('[data-all-good]')?.addEventListener('click', () => {
            panel.querySelectorAll('.check-row').forEach((row) => {
                if (!row.querySelector('input[type=radio]:checked')) row.querySelector('input[value="GOOD"]').checked = true;
            });
            update();
        });
        saveBtn.addEventListener('click', async () => {
            const rows = changed().map(rowState).filter((s) => s.status !== 'PENDING');
            if (!rows.length) { toast('Pick a status for the changed items first.', 'error'); return; }
            saveBtn.disabled = true;
            try {
                await put(`/api/appointments/${id}/checklist`, { results: rows.map((s) => ({ resultId: s.id, status: s.status, remarks: s.remarks || null })) });
                toast(`Saved ${rows.length} item(s)`);
                again();
            } catch (err) { showError(err); saveBtn.disabled = false; }
        });
    }

    /* ---------- procedures ---------- */
    root.querySelector('[data-add-proc]')?.addEventListener('click', async () => {
        const items = await get(`/api/packages/${a.packageId}/items`);
        openForm({
            title: 'Record a procedure', submitLabel: 'Record',
            fields: [
                { name: 'serviceItemId', label: 'Checklist item it relates to', type: 'select', cast: 'int', placeholderOption: 'None / other work',
                  options: options(items, 'id', (i) => i.name) },
                { name: 'description', label: 'What was done', type: 'textarea', required: true, maxlength: 500, placeholder: 'e.g. Replaced oil filter, refilled 4 L 5W-30' },
                { name: 'additionalCost', label: 'Extra charge (₱)', type: 'number', min: 0, step: '0.01', help: 'Only parts or work beyond the package price.' }
            ],
            onSubmit: async (d) => { await post(`/api/appointments/${id}/procedures`, d); toast('Procedure recorded'); again(); }
        });
    });
    root.querySelectorAll('[data-del-proc]').forEach((b) => b.addEventListener('click', async () => {
        if (!await confirmDialog({ title: 'Remove this procedure?', message: 'Use this for mistakes only.', confirmLabel: 'Remove', danger: true })) return;
        try { await del(`/api/appointments/${id}/procedures/${b.dataset.delProc}`); toast('Procedure removed'); again(); } catch (err) { showError(err); }
    }));

    /* ---------- payments ---------- */
    root.querySelector('[data-pay]')?.addEventListener('click', () => openForm({
        title: 'Record payment', submitLabel: 'Record payment',
        intro: `Balance due: ${peso(billing.balance)}. Partial payments are fine.`,
        values: { amount: Number(billing.balance).toFixed(2), method: 'CASH' },
        fields: [
            { name: 'amount', label: 'Amount (₱)', type: 'number', required: true, min: 0.01, max: Number(billing.balance), step: '0.01', col: 'col-sm-6',
              message: `Enter an amount from ₱0.01 up to the balance of ${peso(billing.balance)}. Overpayments aren't accepted.`,
              help: `Up to ${peso(billing.balance)}` },
            { name: 'method', label: 'Method', type: 'select', required: true, placeholderOption: false, options: enumOptions(METHODS), col: 'col-sm-6' },
            { name: 'reference', label: 'Reference no.', maxlength: 100, help: 'GCash/Maya/bank reference or card approval code.' }
        ],
        onSubmit: async (d) => {
            const p = await post(`/api/appointments/${id}/payments`, d);
            toast(`Payment recorded · ${p.receiptNumber}`);
            location.hash = `#/receipt/${p.id}`;
        }
    }));
}
