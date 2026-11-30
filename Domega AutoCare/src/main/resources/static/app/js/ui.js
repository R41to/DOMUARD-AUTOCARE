// Small UI toolkit: safe HTML templating, formatting, toasts, modal forms and confirms.

/* ---------------- safe templating ----------------
   html`<p>${value}</p>` escapes every value. Wrap trusted markup in raw(). Arrays are joined. */
class Raw { constructor(s) { this.s = s; } toString() { return this.s; } }
export const raw = (s) => new Raw(String(s));

const ESC = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
export const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ESC[c]);

function renderValue(v) {
    if (v === null || v === undefined || v === false) return '';
    if (v instanceof Raw) return v.s;
    if (Array.isArray(v)) return v.map(renderValue).join('');
    return esc(v);
}

export function html(strings, ...values) {
    let out = strings[0];
    values.forEach((v, i) => { out += renderValue(v) + strings[i + 1]; });
    return new Raw(out);
}

export function setHtml(el, content) { el.innerHTML = renderValue(content); }

/* ---------------- formatting ---------------- */
const pesoFmt = new Intl.NumberFormat('en-PH', { style: 'currency', currency: 'PHP' });
const numFmt = new Intl.NumberFormat('en-PH');
const dateFmt = new Intl.DateTimeFormat('en-PH', { year: 'numeric', month: 'short', day: 'numeric' });
const dateTimeFmt = new Intl.DateTimeFormat('en-PH', { year: 'numeric', month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' });
const timeFmt = new Intl.DateTimeFormat('en-PH', { hour: 'numeric', minute: '2-digit' });

const toDate = (v) => (v instanceof Date ? v : new Date(v));
export const peso = (n) => (n === null || n === undefined ? '—' : pesoFmt.format(Number(n)));
export const num = (n) => (n === null || n === undefined ? '—' : numFmt.format(n));
export const km = (n) => (n === null || n === undefined ? '—' : numFmt.format(n) + ' km');
export const fmtDate = (v) => (v ? dateFmt.format(toDate(v)) : '—');
export const fmtDateTime = (v) => (v ? dateTimeFmt.format(toDate(v)) : '—');
export const fmtTime = (v) => (v ? timeFmt.format(toDate(v)) : '—');

/** 'TIRES_AND_WHEELS' -> 'Tires and wheels' */
export function label(e) {
    if (!e) return '';
    const special = { GCASH: 'GCash', MAYA: 'Maya', CVT: 'CVT', BANK_TRANSFER: 'Bank transfer', AIR_CONDITIONING: 'Air conditioning' };
    if (special[e]) return special[e];
    const s = String(e).toLowerCase().replace(/_/g, ' ');
    return s.charAt(0).toUpperCase() + s.slice(1);
}

export const STATUS_TEXT = {
    SCHEDULED: 'Scheduled', IN_PROGRESS: 'In progress', COMPLETED: 'Completed', CANCELLED: 'Cancelled',
    PENDING: 'Pending', GOOD: 'Good', NEEDS_ATTENTION: 'Needs attention', NEEDS_REPLACEMENT: 'Needs replacement',
    NOT_APPLICABLE: 'Not applicable', UNPAID: 'Unpaid', PARTIAL: 'Partly paid', PAID: 'Paid',
    NEVER_SERVICED: 'Never serviced', OK: 'OK', DUE_SOON: 'Due soon', OVERDUE: 'Overdue'
};
export const badge = (status) => html`<span class="badge-status st-${status}">${STATUS_TEXT[status] || label(status)}</span>`;

/** Value for <input type="datetime-local">: 'YYYY-MM-DDTHH:mm' in local time. */
export function toLocalInput(v) {
    const d = toDate(v);
    const pad = (n) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}
export function todayIso() { return toLocalInput(new Date()).slice(0, 10); }
export function nextHour() { const d = new Date(); d.setMinutes(0, 0, 0); d.setHours(d.getHours() + 1); return toLocalInput(d); }

/* ---------------- toasts ---------------- */
export function toast(message, kind = 'success') {
    const box = document.getElementById('toasts');
    const icon = kind === 'error' ? 'exclamation-octagon' : 'check-circle';
    const el = document.createElement('div');
    el.className = 'toast align-items-center border-2 border-dark';
    el.setAttribute('role', kind === 'error' ? 'alert' : 'status');
    el.innerHTML = html`<div class="d-flex"><div class="toast-body fw-semibold"><i class="bi bi-${icon} me-2"></i>${message}</div>
        <button type="button" class="btn-close me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button></div>`.s;
    box.append(el);
    const t = new bootstrap.Toast(el, { delay: kind === 'error' ? 6000 : 3000 });
    el.addEventListener('hidden.bs.toast', () => el.remove());
    t.show();
}

/** Shows an API error as a toast; returns nothing so callers can `catch(showError)`. */
export function showError(err) { toast(err?.message || 'Something went wrong', 'error'); }

/* ---------------- modal forms ----------------
   fields: [{ name, label, type, required, options:[{value,label}], value, help, col, min, max, step, placeholder }]
   onSubmit(data) may throw ApiError; field errors are shown under the matching inputs. */
const modalEl = () => document.getElementById('app-modal');
let modal;
function getModal() { if (!modal) modal = new bootstrap.Modal(modalEl()); return modal; }

function fieldHtml(f, values) {
    const id = 'f-' + f.name;
    const val = values[f.name] ?? f.value ?? '';
    const req = f.required ? raw(' required') : '';
    const col = f.col || 'col-12';
    const help = f.help ? html`<div class="form-text">${f.help}</div>` : '';
    const attrs = raw([
        f.min !== undefined ? ` min="${esc(f.min)}"` : '', f.max !== undefined ? ` max="${esc(f.max)}"` : '',
        f.step !== undefined ? ` step="${esc(f.step)}"` : '', f.placeholder ? ` placeholder="${esc(f.placeholder)}"` : '',
        f.maxlength ? ` maxlength="${esc(f.maxlength)}"` : '', f.autocomplete ? ` autocomplete="${esc(f.autocomplete)}"` : '',
        f.pattern ? ` pattern="${esc(f.pattern)}"` : '', f.minlength ? ` minlength="${esc(f.minlength)}"` : '',
        f.message ? ` data-msg="${esc(f.message)}"` : ''
    ].join(''));
    let input;
    if (f.type === 'select') {
        input = html`<select class="form-select" id="${id}" name="${f.name}"${req}>
            ${f.placeholderOption !== false ? html`<option value="">${f.placeholderOption || 'Choose…'}</option>` : ''}
            ${(f.options || []).map((o) => html`<option value="${o.value}"${String(o.value) === String(val) ? raw(' selected') : ''}>${o.label}</option>`)}
        </select>`;
    } else if (f.type === 'textarea') {
        input = html`<textarea class="form-control" id="${id}" name="${f.name}" rows="${f.rows || 3}"${req}${attrs}>${val}</textarea>`;
    } else if (f.type === 'checkbox') {
        return html`<div class="${col}"><div class="form-check form-switch">
            <input class="form-check-input" type="checkbox" role="switch" id="${id}" name="${f.name}"${val ? raw(' checked') : ''}>
            <label class="form-check-label fw-semibold" for="${id}">${f.label}</label>${help}
            <div class="invalid-feedback" data-err="${f.name}"></div></div></div>`;
    } else {
        input = html`<input class="form-control" type="${f.type || 'text'}" id="${id}" name="${f.name}" value="${val}"${req}${attrs}>`;
    }
    return html`<div class="${col}"><label class="form-label" for="${id}">${f.label}${f.required ? '' : html` <span class="text-body-secondary fw-normal">(optional)</span>`}</label>
        ${input}${help}<div class="invalid-feedback" data-err="${f.name}"></div></div>`;
}

function readForm(form, fields) {
    const data = {};
    fields.forEach((f) => {
        const el = form.elements[f.name];
        if (!el) return;
        if (f.type === 'checkbox') { data[f.name] = el.checked; return; }
        let v = el.value.trim();
        if (v === '') { data[f.name] = null; return; }
        if (f.type === 'number') v = Number(v);
        if (f.cast === 'int') v = parseInt(v, 10);
        data[f.name] = v;
    });
    return data;
}

function showFieldErrors(form, err) {
    form.querySelectorAll('.is-invalid').forEach((el) => el.classList.remove('is-invalid'));
    const alertBox = form.querySelector('.form-alert');
    const fe = err.fieldErrors || {};
    let matched = 0;
    Object.entries(fe).forEach(([name, msg]) => {
        const input = form.elements[name];
        const slot = form.querySelector(`[data-err="${CSS.escape(name)}"]`);
        if (input && slot) { input.classList.add('is-invalid'); slot.textContent = msg; matched++; }
    });
    const unmatched = Object.entries(fe).filter(([n]) => !form.elements[n]).map(([n, m]) => `${n}: ${m}`);
    const text = matched && !unmatched.length ? 'Check the highlighted fields.' : [err.message, ...unmatched].join(' · ');
    alertBox.textContent = text;
    alertBox.hidden = false;
}

/** Shows the browser's own reason (e.g. "must be 850 or less") under each invalid field. Returns true if valid. */
export function explainInvalid(form) {
    if (form.checkValidity()) return true;
    form.classList.add('was-validated');
    [...form.elements].forEach((el) => {
        if (!el.name || el.validity?.valid !== false) return;
        const slot = form.querySelector(`[data-err="${CSS.escape(el.name)}"]`) || el.parentElement.querySelector('.invalid-feedback');
        if (slot) slot.textContent = el.dataset.msg || el.validationMessage;
    });
    form.querySelector(':invalid')?.focus();
    return false;
}

export function openForm({ title, fields, values = {}, submitLabel = 'Save', intro, size, onSubmit }) {
    const content = modalEl().querySelector('.modal-content');
    modalEl().querySelector('.modal-dialog').className = 'modal-dialog modal-dialog-scrollable modal-fullscreen-sm-down' + (size ? ' modal-' + size : '');
    content.innerHTML = html`
        <form novalidate>
            <div class="modal-header"><h2 class="modal-title fs-4" id="app-modal-title">${title}</h2>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button></div>
            <div class="modal-body">
                ${intro ? html`<p>${intro}</p>` : ''}
                <div class="alert alert-danger form-alert" role="alert" hidden></div>
                <div class="row g-3">${fields.map((f) => fieldHtml(f, values))}</div>
            </div>
            <div class="modal-footer">
                <button type="button" class="btn btn-outline-dark" data-bs-dismiss="modal">Cancel</button>
                <button type="submit" class="btn btn-primary">${submitLabel}</button>
            </div>
        </form>`.s;
    const form = content.querySelector('form');
    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!explainInvalid(form)) return;
        const btn = form.querySelector('[type=submit]');
        btn.disabled = true;
        try {
            await onSubmit(readForm(form, fields), form);
            getModal().hide();
        } catch (err) {
            showFieldErrors(form, err);
        } finally {
            btn.disabled = false;
        }
    });
    modalEl().addEventListener('shown.bs.modal', () => form.querySelector('input,select,textarea')?.focus(), { once: true });
    getModal().show();
    return form;
}

export function confirmDialog({ title = 'Are you sure?', message, confirmLabel = 'Confirm', danger = false }) {
    return new Promise((resolve) => {
        const content = modalEl().querySelector('.modal-content');
        modalEl().querySelector('.modal-dialog').className = 'modal-dialog';
        content.innerHTML = html`
            <div class="modal-header"><h2 class="modal-title fs-4" id="app-modal-title">${title}</h2>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button></div>
            <div class="modal-body"><p class="mb-0">${message}</p></div>
            <div class="modal-footer">
                <button type="button" class="btn btn-outline-dark" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="btn ${danger ? 'btn-danger' : 'btn-primary'}" data-ok>${confirmLabel}</button>
            </div>`.s;
        let ok = false;
        content.querySelector('[data-ok]').addEventListener('click', () => { ok = true; getModal().hide(); });
        modalEl().addEventListener('hidden.bs.modal', () => resolve(ok), { once: true });
        getModal().show();
    });
}

/* ---------------- page helpers ---------------- */
export function loading(el) { setHtml(el, html`<div class="py-5 text-center text-body-secondary"><div class="spinner-border" role="status"></div><div class="mt-2">Loading…</div></div>`); }

export function errorBlock(err) {
    return html`<div class="panel"><h2 class="h4">Couldn't load this page</h2><p class="mb-2">${err?.message || 'Unknown error'}</p>
        <a href="#/" class="btn btn-outline-dark btn-sm">Back to the board</a></div>`;
}

export const options = (list, valueKey, labelFn) => list.map((x) => ({ value: x[valueKey], label: labelFn(x) }));
export const enumOptions = (values) => values.map((v) => ({ value: v, label: label(v) }));

/** Debounce for search boxes. */
export function debounce(fn, ms = 300) { let t; return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); }; }
