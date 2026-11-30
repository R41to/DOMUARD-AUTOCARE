// The shop board: one day's appointments in three lanes, in the order a car moves through the shop.
import { get } from '../api.js';
import { auth } from '../auth.js';
import { html, setHtml, fmtTime, fmtDate, todayIso, showError } from '../ui.js';

const LANES = [
    ['SCHEDULED', 'Waiting'],
    ['IN_PROGRESS', 'On the lift'],
    ['COMPLETED', 'Done']
];

function shiftDay(iso, days) {
    const d = new Date(iso + 'T00:00');
    d.setDate(d.getDate() + days);
    return d.toLocaleDateString('en-CA'); // YYYY-MM-DD
}

const job = (a) => html`<a class="job" href="#/appointments/${a.id}">
    <div class="d-flex justify-content-between align-items-center gap-2"><span class="time">${fmtTime(a.scheduledAt)}</span><span class="d-flex align-items-center gap-1">${a.createdBy === 'website' ? html` <span class="badge-online" title="Booked by the customer on the website"><i class="bi bi-globe2"></i>Online</span>` : ''}<span class="plate">${a.plateNumber}</span></span></div>
    <div>${a.vehicle}</div>
    <div class="small">${a.packageName} · ${a.customerName}</div>
    <div class="small">${a.mechanicName ? html`<i class="bi bi-person-gear me-1"></i>${a.mechanicName}` : html`<span class="warn"><i class="bi bi-exclamation-triangle me-1"></i>No mechanic yet</span>`}</div>
</a>`;

export async function render(root, _p, query) {
    const day = query.day || todayIso();
    const list = await get('/api/appointments', { from: day, to: day });
    const byStatus = (s) => list.filter((a) => a.status === s).sort((x, y) => x.scheduledAt.localeCompare(y.scheduledAt));
    const cancelled = byStatus('CANCELLED');
    const isToday = day === todayIso();
    const unassigned = byStatus('SCHEDULED').filter((a) => !a.mechanicId).length;
    const online = list.filter((a) => a.createdBy === 'website' && a.status !== 'CANCELLED').length;

    setHtml(root, html`
      <div class="page-head">
        <div><h1>${isToday ? 'Today' : fmtDate(day + 'T00:00')}</h1>
          <p class="sub">Hi ${auth.me.fullName.split(' ')[0]}. ${list.length - cancelled.length} car(s) on the board${online ? `, ${online} booked online` : ''}${unassigned ? html`, <strong>${unassigned} still need a mechanic</strong>` : ''}.</p></div>
        <div class="d-flex gap-2 flex-wrap align-items-center day-nav">
          <div class="btn-group" role="group" aria-label="Change day">
            <a class="btn btn-outline-dark" href="#/?day=${shiftDay(day, -1)}" aria-label="Previous day"><i class="bi bi-chevron-left"></i></a>
            <a class="btn btn-outline-dark${isToday ? ' active' : ''}" href="#/">Today</a>
            <a class="btn btn-outline-dark" href="#/?day=${shiftDay(day, 1)}" aria-label="Next day"><i class="bi bi-chevron-right"></i></a>
          </div>
          <label class="visually-hidden" for="day">Pick a day</label>
          <input class="form-control" type="date" id="day" value="${day}">
          <a class="btn btn-primary" href="#/book"><i class="bi bi-calendar-plus me-1"></i>Book</a>
          <a class="btn btn-secondary" href="#/customers"><i class="bi bi-person-plus me-1"></i>Customer</a>
        </div>
      </div>
      <div class="lanes">${LANES.map(([status, title]) => {
          const jobs = byStatus(status);
          return html`<section class="lane lane-${status}" aria-label="${title}">
            <div class="lane-head"><span>${title}</span><span class="count">${jobs.length}</span></div>
            <div class="lane-body">${jobs.length ? jobs.map(job) : html`<div class="empty small">Nothing here.</div>`}</div>
          </section>`;
      })}</div>
      ${cancelled.length ? html`<p class="small text-body-secondary mt-3">${cancelled.length} cancelled: ${cancelled.map((a, i) => html`${i ? ', ' : ''}<a href="#/appointments/${a.id}">${a.plateNumber}</a>`)}</p>` : ''}
    `);
    root.querySelector('#day').addEventListener('change', (e) => { if (e.target.value) location.hash = '#/?day=' + e.target.value; });
}
