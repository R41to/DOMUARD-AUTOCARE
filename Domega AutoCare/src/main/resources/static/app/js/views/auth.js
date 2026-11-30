// Sign in, create account, and the "waiting for access" screen.
import { post } from '../api.js';
import { auth, login, loadMe, logout } from '../auth.js';
import { html, setHtml, toast } from '../ui.js';
import { explainInvalid } from '../ui.js';

/** Left half: the homepage's hero, in miniature. Right half: the form. */
function authLayout(headline, tag, blurb, card) {
    return html`
    <div class="auth">
      <section class="auth-hero" aria-hidden="true">
        <a class="brand" href="/" tabindex="-1">DOMEGA<span class="omega">Ω</span></a>
        <div class="d-flex flex-column gap-3">
          <div class="display-head h1 m-0" style="font-size: clamp(3rem, 7vw, 6.5rem)">${headline}</div>
          <span class="tag">${tag}</span>
          <p>${blurb}</p>
        </div>
        <div class="giant">Ω</div>
      </section>
      <section class="auth-side"><div class="auth-card">${card}</div></section>
    </div>`;
}

function fieldErrors(form, err) {
    form.querySelectorAll('.is-invalid').forEach((el) => el.classList.remove('is-invalid'));
    Object.entries(err.fieldErrors || {}).forEach(([name, msg]) => {
        const input = form.elements[name];
        if (input) { input.classList.add('is-invalid'); input.nextElementSibling.textContent = msg; }
    });
    const box = form.querySelector('.form-alert');
    box.textContent = err.message;
    box.hidden = false;
}

export async function renderLogin(root, _params, query) {
    setHtml(root, authLayout('The shop floor.', 'Staff only.', 'Bookings, check-ins, checklists, payments and receipts for Domega Autocare.', html`
        <h1 class="h2 text-none" style="text-transform:none">Staff sign in</h1>
        <p class="lead-sm">Shop staff and admins. <a href="/">Back to the website</a></p>
        ${query.expired ? html`<div class="alert alert-warning">Your session ended. Sign in again.</div>` : ''}
        ${query.registered ? html`<div class="alert alert-success">Account created. Sign in below.</div>` : ''}
        <form novalidate>
          <div class="alert alert-danger form-alert" role="alert" hidden></div>
          <div class="mb-3"><label class="form-label" for="email">Email</label>
            <input class="form-control" id="email" name="email" type="email" autocomplete="username" required value="${query.email || ''}"><div class="invalid-feedback"></div></div>
          <div class="mb-4"><label class="form-label" for="password">Password</label>
            <input class="form-control" id="password" name="password" type="password" autocomplete="current-password" required minlength="5"><div class="invalid-feedback"></div></div>
          <button class="btn btn-primary w-100" type="submit">Sign in</button>
        </form>
        <p class="mt-4 mb-0 small text-body-secondary">New here? <a href="#/register">Create an account</a>. An admin then gives you shop access.</p>`));
    const form = root.querySelector('form');
    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!explainInvalid(form)) return;
        const btn = form.querySelector('button');
        btn.disabled = true;
        try {
            await login(form.email.value.trim(), form.password.value);
            location.hash = auth.isStaff ? '#/' : '#/pending';
        } catch (err) {
            fieldErrors(form, err.status === 401 ? { message: 'Wrong email or password.' } : err);
        } finally { btn.disabled = false; }
    });
}

export async function renderRegister(root) {
    setHtml(root, authLayout('Join the crew.', 'New account.', "Sign up, then the shop owner gives you staff access. Until then you won't see shop data.", html`
        <h1 class="h2" style="text-transform:none">Create an account</h1>
        <p class="lead-sm">Already have one? <a href="#/login">Sign in</a></p>
        <form novalidate>
          <div class="alert alert-danger form-alert" role="alert" hidden></div>
          <div class="row g-3">
            <div class="col-sm-6"><label class="form-label" for="firstName">First name</label>
              <input class="form-control" id="firstName" name="firstName" required maxlength="30" autocomplete="given-name"><div class="invalid-feedback"></div></div>
            <div class="col-sm-6"><label class="form-label" for="lastName">Last name</label>
              <input class="form-control" id="lastName" name="lastName" required maxlength="30" autocomplete="family-name"><div class="invalid-feedback"></div></div>
            <div class="col-12"><label class="form-label" for="email">Email</label>
              <input class="form-control" id="email" name="email" type="email" required maxlength="100" autocomplete="email"><div class="invalid-feedback"></div></div>
            <div class="col-12"><label class="form-label" for="password">Password</label>
              <input class="form-control" id="password" name="password" type="password" required minlength="5" maxlength="30" autocomplete="new-password"><div class="invalid-feedback"></div>
              <div class="form-text">5 to 30 characters.</div></div>
          </div>
          <button class="btn btn-primary w-100 mt-4" type="submit">Create account</button>
        </form>`));
    const form = root.querySelector('form');
    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!explainInvalid(form)) return;
        const btn = form.querySelector('button');
        btn.disabled = true;
        const body = Object.fromEntries(['firstName', 'lastName', 'email', 'password'].map((k) => [k, form[k].value.trim()]));
        try {
            await post('/api/auth/register', body);
            location.hash = '#/login?registered=1&email=' + encodeURIComponent(body.email);
        } catch (err) { fieldErrors(form, err); } finally { btn.disabled = false; }
    });
}

export async function renderPending(root) {
    if (auth.isStaff) { location.hash = '#/'; return; }
    setHtml(root, authLayout('Almost there.', 'Waiting for access.', 'An admin needs to give your account staff access before you can see shop data.', html`
        <h1 class="h2" style="text-transform:none">Waiting for shop access</h1>
        <p>You're signed in as <strong>${auth.me?.email}</strong>, but an admin hasn't given you staff access yet.
           Ask the shop owner to open <em>Users</em> and grant it. Changing your role signs you out, so sign in again afterwards.</p>
        <div class="d-flex gap-2 flex-wrap mt-4">
            <button class="btn btn-primary" data-check>Check again</button>
            <a class="btn btn-outline-dark" href="#/profile">My profile</a>
            <button class="btn btn-outline-dark" data-logout>Log out</button>
        </div>`));
    root.querySelector('[data-check]').addEventListener('click', async () => {
        await loadMe();
        if (auth.isStaff) { toast('Access granted. Welcome!'); location.hash = '#/'; }
        else toast('Still waiting for an admin.', 'error');
    });
    root.querySelector('[data-logout]').addEventListener('click', () => { logout(); location.hash = '#/login'; });
}
