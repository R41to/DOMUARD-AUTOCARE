// Home page behaviour: mobile menu, moving bands, shop info and packages from the public API,
// and the booking form.
(() => {
    const MARQUEE_WORDS = [
        'OIL CHANGE', 'FLUID CHECKS', 'TIRE ROTATION', 'BRAKE CLEANING',
        'OBD-II SCAN', 'WHEEL ALIGNMENT', 'INJECTOR CLEANING', 'A/C CHECK'
    ];
    // Placeholder photo hints per package tier. Set `photo` to e.g. '/img/basic.jpg' once you have photos.
    const PACKAGE_PHOTOS = {
        BASIC:    { photo: null, hint: 'Fresh oil going in, filter in hand' },
        STANDARD: { photo: null, hint: 'Wheel off the hub during a tire rotation' },
        FULL:     { photo: null, hint: 'Car on the alignment rig' }
    };
    const CARD_THEMES = ['card-red', 'card-blue', 'card-ivory'];

    const peso = new Intl.NumberFormat('en-PH', { style: 'currency', currency: 'PHP', maximumFractionDigits: 0 });
    const km = new Intl.NumberFormat('en-PH');
    let site = null;

    const el = (tag, props = {}, children = []) => {
        const node = document.createElement(tag);
        Object.assign(node, props);
        children.forEach((c) => node.append(c));
        return node;
    };

    // ---------- mobile menu ----------
    function setupMenu() {
        const toggle = document.querySelector('.nav-toggle');
        const links = document.getElementById('nav-links');
        if (!toggle || !links) return;
        const setOpen = (open) => {
            toggle.setAttribute('aria-expanded', String(open));
            links.classList.toggle('open', open);
        };
        toggle.addEventListener('click', () => setOpen(toggle.getAttribute('aria-expanded') !== 'true'));
        links.querySelectorAll('a').forEach((a) => a.addEventListener('click', () => setOpen(false)));
        window.matchMedia('(min-width: 761px)').addEventListener('change', (e) => { if (e.matches) setOpen(false); });
    }

    // ---------- moving bands (words twice so the loop is seamless) ----------
    function fillMarquees() {
        document.querySelectorAll('[data-marquee]').forEach((track) => {
            for (let pass = 0; pass < 2; pass++) {
                MARQUEE_WORDS.forEach((w) => {
                    track.append(el('span', { className: 'word', textContent: w }));
                    track.append(el('span', { className: 'sep', textContent: 'Ω' }));
                });
            }
        });
    }

    // ---------- shop info from .env (via GET /api/public/site-info) ----------
    async function loadSiteInfo() {
        try {
            const res = await fetch('/api/public/site-info');
            if (!res.ok) return;
            site = await res.json();
            document.querySelectorAll('[data-site]').forEach((node) => {
                const key = node.dataset.site;
                if (key === 'phone') {
                    node.textContent = site.phone;
                    node.href = 'tel:' + site.phone.replace(/[^0-9+]/g, '');
                } else if (key === 'phone-text') {
                    node.textContent = site.phone;
                } else if (site[key]) {
                    node.textContent = site[key];
                }
            });
        } catch { /* keep the placeholders */ }
    }

    // ---------- packages (GET /api/public/packages) ----------
    function packageCard(p, index) {
        const media = PACKAGE_PHOTOS[p.tier] || { photo: null, hint: p.name };
        const photo = media.photo
            ? el('img', { src: media.photo, alt: media.hint, loading: 'lazy' })
            : el('div', { className: 'ph ph-flat' }, [el('span', { textContent: 'PHOTO — ' + media.hint })]);
        if (!media.photo) { photo.setAttribute('role', 'img'); photo.setAttribute('aria-label', media.hint); }

        const hours = p.durationMinutes >= 60
            ? (p.durationMinutes / 60) + (p.durationMinutes === 60 ? ' hour' : ' hours')
            : p.durationMinutes + ' min';

        return el('article', { className: `card lift ${CARD_THEMES[index % CARD_THEMES.length]} tilt-${index % 4}` }, [
            el('div', { className: 'card-photo' }, [photo]),
            el('div', { className: 'card-body' }, [
                el('span', { className: 'chip', textContent: `every ${km.format(p.intervalKm)} km or ${p.intervalMonths} months` }),
                el('h3', { textContent: p.name }),
                el('p', { textContent: p.description }),
                el('div', { className: 'card-meta' }, [
                    el('span', { className: 'card-price', textContent: peso.format(p.price) }),
                    el('span', { textContent: `${p.itemCount} checks · about ${hours}` })
                ])
            ])
        ]);
    }

    async function loadPackages() {
        const cards = document.getElementById('cards');
        const select = document.getElementById('package-select');
        try {
            const res = await fetch('/api/public/packages');
            if (!res.ok) throw new Error(res.status);
            const packages = await res.json();
            cards.replaceChildren(...packages.map(packageCard));
            packages.forEach((p) => select.append(el('option', { value: p.id, textContent: `${p.name} — ${peso.format(p.price)}` })));
        } catch {
            cards.replaceChildren(el('p', { className: 'cards-status', textContent: "Couldn't load the packages right now. Call us and we'll walk you through them." }));
        }
    }

    // ---------- booking form: POST /api/public/bookings creates a real appointment ----------
    const when = new Intl.DateTimeFormat('en-PH', { weekday: 'long', month: 'long', day: 'numeric', hour: 'numeric', minute: '2-digit' });
    const localDate = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

    function setupBooking() {
        const form = document.getElementById('book-form');
        const notice = document.getElementById('book-notice');
        const errorBox = document.getElementById('book-error');
        const date = document.getElementById('book-date');
        const today = new Date();
        const tomorrow = new Date(today); tomorrow.setDate(today.getDate() + 1);
        const latest = new Date(today); latest.setDate(today.getDate() + 90);
        date.min = localDate(today); date.max = localDate(latest); date.value = localDate(tomorrow);

        const clearErrors = () => {
            form.querySelectorAll('[data-err]').forEach((s) => { s.textContent = ''; });
            form.querySelectorAll('[aria-invalid]').forEach((i) => i.removeAttribute('aria-invalid'));
            errorBox.hidden = true;
        };
        const fieldError = (name, message) => {
            const slot = form.querySelector(`[data-err="${name}"]`);
            const input = form.elements[name] || (name === 'scheduledAt' ? form.elements.date : null);
            if (input) input.setAttribute('aria-invalid', 'true');
            if (slot) { slot.textContent = message; return true; }
            return false;
        };

        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            clearErrors();
            if (!form.checkValidity()) {
                [...form.elements].filter((i) => i.name && !i.validity.valid).forEach((i) => fieldError(i.name, i.dataset.msg || i.validationMessage));
                form.querySelector('[aria-invalid="true"]')?.focus();
                return;
            }
            const f = form.elements;
            const text = (name) => f[name].value.trim() || null;
            const body = {
                firstName: text('firstName'), lastName: text('lastName'), phone: text('phone'), email: text('email'),
                plateNumber: text('plateNumber'), make: text('make'), model: text('model'),
                year: Number(f.year.value), fuelType: f.fuelType.value, transmission: f.transmission.value,
                odometerKm: f.odometerKm.value === '' ? null : Number(f.odometerKm.value),
                packageId: Number(f.packageId.value),
                scheduledAt: `${f.date.value}T${f.time.value}:00`,
                notes: text('notes'), website: f.website.value || null
            };
            const button = form.querySelector('.submit');
            button.disabled = true;
            button.textContent = 'Booking…';
            try {
                const res = await fetch('/api/public/bookings', {
                    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body)
                });
                const data = await res.json().catch(() => ({}));
                if (!res.ok) {
                    const errors = Object.entries(data.fieldErrors || {});
                    const unshown = errors.filter(([name, message]) => !fieldError(name, message));
                    if (!errors.length || unshown.length) {
                        errorBox.textContent = errors.length ? unshown.map(([, m]) => m).join(' ')
                            : (data.message || 'Something went wrong. Please try again or call the shop.');
                        errorBox.hidden = false;
                        errorBox.scrollIntoView({ behavior: 'smooth', block: 'center' });
                    } else {
                        form.querySelector('[aria-invalid="true"]')?.focus();
                    }
                    return;
                }
                notice.className = 'notice success';
                notice.replaceChildren(
                    el('strong', { textContent: `You're on the lift, ${body.firstName}!` }),
                    el('span', { textContent: `${data.packageName} for ${data.plateNumber}, ${when.format(new Date(data.scheduledAt))}. ` +
                        `Reference #${data.reference} · ${peso.format(data.quotedPrice)}. ` +
                        `Need to change it? Call ${site?.phone || 'the shop'}.` }));
                notice.hidden = false;
                form.hidden = true;
                notice.scrollIntoView({ behavior: 'smooth', block: 'center' });
            } catch {
                errorBox.textContent = `We couldn't reach the server. Please try again or call ${site?.phone || 'the shop'}.`;
                errorBox.hidden = false;
            } finally {
                button.disabled = false;
                button.textContent = 'Get me on the lift →';
            }
        });
    }

    document.addEventListener('DOMContentLoaded', () => {
        setupMenu();
        fillMarquees();
        setupBooking();
        loadSiteInfo();
        loadPackages();
    });
})();
