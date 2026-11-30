// Printable receipt for one payment.
import { get } from '../api.js';
import { html, setHtml, peso, km, label, fmtDateTime, badge } from '../ui.js';

export async function render(root, { id }) {
    const [r, site] = await Promise.all([get(`/api/payments/${id}/receipt`), get('/api/public/site-info').catch(() => null)]);
    setHtml(root, html`
      <div class="d-flex flex-wrap gap-2 justify-content-between mb-3 d-print-none">
        <a class="btn btn-outline-dark" href="#/appointments/${r.appointmentId}"><i class="bi bi-arrow-left me-1"></i>Back to appointment</a>
        <button class="btn btn-primary" data-print><i class="bi bi-printer me-1"></i>Print or save as PDF</button>
      </div>
      <article class="receipt" aria-label="Receipt ${r.receiptNumber}">
        <div class="text-center">
          <h1>${site?.name || 'Domega Autocare Services'}</h1>
          ${site ? html`<div class="small">${site.address}<br>${site.phone}</div>` : ''}
          <div class="fw-bold mt-2">PAYMENT RECEIPT</div>
          <div>${r.receiptNumber}</div>
          <div class="small">${fmtDateTime(r.issuedAt)}</div>
        </div>
        <div class="rule"></div>
        <table class="small"><tbody>
          <tr><td>Customer</td><td class="text-end">${r.customerName}</td></tr>
          ${r.customerPhone ? html`<tr><td>Phone</td><td class="text-end">${r.customerPhone}</td></tr>` : ''}
          <tr><td>Vehicle</td><td class="text-end">${r.plateNumber} · ${r.vehicle}</td></tr>
          <tr><td>Odometer</td><td class="text-end">${km(r.odometerKm)}</td></tr>
          <tr><td>Service date</td><td class="text-end">${fmtDateTime(r.serviceDate)}</td></tr>
          <tr><td>Mechanic</td><td class="text-end">${r.mechanicName || '—'}</td></tr>
        </tbody></table>
        <div class="rule"></div>
        <table><tbody>
          ${r.lines.map((l) => html`<tr><td>${l.description}</td><td class="text-end money">${peso(l.amount)}</td></tr>`)}
          <tr class="fw-bold"><td>Total</td><td class="text-end money">${peso(r.total)}</td></tr>
        </tbody></table>
        <div class="rule"></div>
        <table><tbody>
          <tr class="fw-bold"><td>Amount paid (${label(r.method)})</td><td class="text-end money">${peso(r.amountPaid)}</td></tr>
          ${r.reference ? html`<tr class="small"><td>Reference</td><td class="text-end">${r.reference}</td></tr>` : ''}
          <tr><td>Paid to date</td><td class="text-end money">${peso(r.totalPaidToDate)}</td></tr>
          <tr><td>Balance</td><td class="text-end money">${peso(r.balance)}</td></tr>
          <tr><td>Status</td><td class="text-end">${badge(r.paymentStatus)}</td></tr>
        </tbody></table>
        <div class="rule"></div>
        <p class="small text-center mb-0">Received by ${r.receivedBy}. Thank you!<br>Keep this receipt for your maintenance records.</p>
      </article>`);
    root.querySelector('[data-print]').addEventListener('click', () => window.print());
}
