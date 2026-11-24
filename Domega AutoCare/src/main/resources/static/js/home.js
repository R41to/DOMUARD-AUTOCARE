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
            const notSure = select.querySelector('option[value="Not sure"]');
            packages.forEach((p) => select.insertBefore(el('option', { value: p.name, textContent: `${p.name} — ${peso.format(p.price)}` }), notSure));
        } catch {
            cards.replaceChildren(el('p', { className: 'cards-status', textContent: "Couldn't load the packages right now. Call us and we'll walk you through them." }));
        }
    }

    // ---------- booking form ----------
    // The API has no public booking endpoint yet (appointments are created by staff),
    // so for now the form checks the fields and points the customer to the phone.
    // TODO: POST to a public booking-request endpoint once the backend has one.
    function setupBooking() {
        const form = document.getElementById('book-form');
        const notice = document.getElementById('book-notice');
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            if (!form.reportValidity()) return;
            const name = form.elements.name.value.trim();
            const phone = site?.phone || 'the shop';
            notice.textContent = `Thanks, ${name}. Online booking isn't live yet — call or text ${phone} and we'll lock in your slot.`;
            notice.hidden = false;
            notice.scrollIntoView({ behavior: 'smooth', block: 'center' });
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
