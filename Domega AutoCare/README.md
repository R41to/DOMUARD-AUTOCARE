# iACADEMY PMS: Preventive Maintenance Service system

A Spring Boot REST API for a shop that does **vehicle maintenance, inspections and servicing only**
(no accident, collision, bodywork or major repairs). Everything revolves around three packages:

| Package | Covers |
| --- | --- |
| **Basic PMS** (11 items) | Engine oil + filter replacement, fluid level checks, tire pressure, battery, brake pads, lights, wipers, general visual inspection |
| **Standard PMS** (22 items) | Everything in Basic **+** air/cabin filters, brake cleaning, tire rotation, battery voltage test, radiator/cooling/belt/hose inspection, OBD-II scan, undercarriage |
| **Full PMS** (35 items) | Everything in Standard **+** transmission/brake/coolant fluid service (if due), spark plugs (if due), throttle body and injector cleaning, wheel alignment and balancing, suspension, steering, A/C |

Stack: Java 17, Spring Boot 4.1, Spring Security + JWT, Spring Data JPA, **SQLite**, Swagger (springdoc).
The UI (HTML/CSS/JS/Bootstrap) comes later and will call this API; CORS is already set up for local front ends.

> **Status:** the code was written without access to Maven Central, so it has been syntax-checked but **not yet
> compiled or run**. First step on your machine: `./mvnw test`. See "First run" below.

## First run

1. Open the folder in IntelliJ as a Maven project (JDK 17+), or use a terminal.
2. `./mvnw test` (Windows: `.\mvnw.cmd test`) runs the integration tests against a throw-away SQLite file.
3. `./mvnw spring-boot:run` starts the API. The SQLite file `pms.db` is created in the working directory.
4. Open **http://localhost:8080/docs** (Swagger). `POST /api/auth/login`, copy the `token`, click **Authorize**, paste it.

5. Open **http://localhost:8080** for the public home page (Domega Autocare).

### Settings and secrets (.env)

`application.properties` imports a `.env` file from the folder you start the app in. `.env` is gitignored;
`.env.example` is the committed template. New machine: `cp .env.example .env`, then fill it in.
Real environment variables (hosting dashboard, Docker `-e`) override `.env`. The API-key entries
(PayMongo, Semaphore SMS, SMTP) are placeholders exposed as `app.keys.*`; no code uses them yet.

### Staff app (http://localhost:8080/app)

Everything the API does, as screens. Sign in with a demo account (e.g. `admin@pms.test` / `Password123!`).

* **Board** (`#/`): one day's cars in three lanes — Waiting, On the lift, Done — with a day picker.
* **Appointments**: filter by status, mechanic and dates; **Book a PMS** (shows what's due for the vehicle).
  Each appointment page runs the whole flow: reschedule, assign mechanic, check in (odometer), inspection checklist
  (Good / Attention / Replace / N/A, with "mark every pending item Good"), work done with extra charges,
  complete, record payments, printable receipt.
* **Customers** and **Vehicles**: search, add, edit, delete (admin); each vehicle shows its upcoming PMS schedule
  and maintenance history.
* **Packages**: prices, intervals and service items (editing is admin-only). **Mechanics**: admin adds/edits/deactivates.
* **Users** (admin): give new sign-ups staff access, promote to admin, delete.
* **My profile**: change name or password.

Files: `src/main/resources/static/app/` (`index.html`, `css/app.css`, `js/main.js` router, `js/api.js`, `js/ui.js`,
one file per screen in `js/views/`). Bootstrap 5.3 and Bootstrap Icons are bundled in `static/vendor/` (no CDN).
The token is kept in `sessionStorage`, so closing the tab signs you out. The app only hides buttons by role;
the API still checks every request.

### Home page and theme

* Files: `src/main/resources/static/` → `index.html`, `css/theme.css`, `css/home.css`, `js/home.js`.
* **Colors are global**: the homepage and the staff app both link `css/theme.css` first, and all colors come from its
  variables (`--bg`, `--text`, `--accent`, `--accent-2`, plus `--ok`, `--warn`, `--caution` for status badges). Change them there once.
* The page reads `GET /api/public/packages` and `GET /api/public/site-info` (no login; read-only).
  Shop name, address, hours and phone come from `SHOP_*` in `.env`.
* The booking form does not create appointments yet: the API only lets staff book. It shows a "call us" message
  until a public booking-request endpoint exists (see the TODO in `home.js`).

If you change an entity later and the schema gets out of sync, stop the app and delete `pms.db` (dev only; it is recreated and re-seeded).

### Demo accounts (password `Password123!`)

Created only while `app.demo.enabled=true` (the default locally).

| Email | Roles | Can do |
| --- | --- | --- |
| `admin@pms.test` | admin + staff | Everything, including prices, mechanics, deletes and user management |
| `staff@pms.test` | staff | Day-to-day work: customers, vehicles, appointments, checklist, procedures, payments |
| `newuser@pms.test` | user only | Log in and edit own profile, **nothing else** until an admin grants staff access |

Demo data also includes 3 mechanics and one customer (Ana Garcia, plate `ABC1234`).

## Roles and security

* Passwords are BCrypt-hashed; login returns a signed JWT (default 1 hour) sent as `Authorization: Bearer <token>`.
* Roles are read from the database on every request, never trusted from the token. Changing a password, or an admin changing someone's role, invalidates their old tokens.
* **Public registration never grants shop access.** A new account is `ROLE_USER` only; an admin gives staff access with `PUT /api/admin/users/{id}/role/staff`. This keeps strangers away from customer data.
* Admin-only: package prices/items, mechanics (add/edit/delete), deleting customers/vehicles, user management.

## Workflow (Swagger order)

1. **Customers** `POST /api/customers` then **Vehicles** `POST /api/vehicles` (needs `customerId`).
2. **Book**: `POST /api/appointments` (vehicle, package, optional mechanic, date/time). The package price is locked in at booking.
3. **Assign mechanic**: `PUT /api/appointments/{id}/mechanic` (or pass `mechanicId` when booking).
4. **Check in**: `POST /api/appointments/{id}/start` with the odometer reading. This generates the **inspection checklist** from the package (all `PENDING`).
5. **Inspect**: `PUT /api/appointments/{id}/checklist/{resultId}` or bulk `PUT /api/appointments/{id}/checklist`. Each item becomes `GOOD`, `NEEDS_ATTENTION`, `NEEDS_REPLACEMENT` (or `NOT_APPLICABLE`, e.g. spark plugs on a diesel).
6. **Record procedures**: `POST /api/appointments/{id}/procedures` (what was done, optional `additionalCost` for parts beyond the package).
7. **Complete**: `POST /api/appointments/{id}/complete`. Refused while any checklist item is still `PENDING`.
8. **Pay**: `POST /api/appointments/{id}/payments` (full or partial; cash, GCash, Maya, card, bank transfer). Each payment gets a receipt number.
9. **Receipt**: `GET /api/payments/{paymentId}/receipt` returns printable receipt data (customer, vehicle, lines, amount paid, balance).
10. **History / schedule**: `GET /api/vehicles/{id}/history` and `GET /api/vehicles/{id}/pms-schedule`.

### Endpoint summary

| Area | Endpoints |
| --- | --- |
| Public (no token) | `GET /api/public/packages`, `GET /api/public/site-info` |
| Auth | `POST /api/auth/register`, `POST /api/auth/login` |
| Profile | `GET/PUT /api/users/me`, `PUT /api/users/me/password` |
| Customers | `GET/POST /api/customers` (`?q=`), `GET/PUT/DELETE /api/customers/{id}`, `GET /api/customers/{id}/vehicles` |
| Vehicles | `GET/POST /api/vehicles` (`?q=&customerId=`), `GET/PUT/DELETE /api/vehicles/{id}`, `/history`, `/pms-schedule` |
| Packages | `GET /api/packages`, `GET/PUT /api/packages/{id}`, `GET /api/packages/{id}/items`; `GET/POST /api/service-items`, `PUT /api/service-items/{id}` |
| Mechanics | `GET/POST /api/mechanics`, `GET/PUT/DELETE /api/mechanics/{id}` |
| Appointments | `GET/POST /api/appointments` (`?status=&from=&to=&vehicleId=&mechanicId=`), `GET/PUT /{id}`, `PUT /{id}/mechanic`, `POST /{id}/start`, `/complete`, `/cancel` |
| Checklist | `GET/PUT /api/appointments/{id}/checklist`, `PUT .../checklist/{resultId}` |
| Procedures | `GET/POST /api/appointments/{id}/procedures`, `DELETE .../procedures/{procedureId}` |
| Payments | `GET /api/appointments/{id}/billing`, `GET/POST /api/appointments/{id}/payments`, `GET /api/payments/{id}/receipt` |
| Admin | `GET /api/admin/users`, `PUT /api/admin/users/{id}/role/staff`, `PUT .../role/admin`, `DELETE /api/admin/users/{id}` |

Errors are JSON `{status, message, timeStamp, fieldErrors}` with 400 (validation), 401 (no/invalid token), 403 (wrong role), 404, 409 (rule conflict).

## Business rules worth knowing

* **Packages are cumulative.** Each service item belongs to the lowest tier that includes it; Standard = Basic + its own, Full = Standard + its own. Edit items with `/api/service-items` (retire with `active=false`, never delete: history keeps pointing at them).
* **Seeded prices and intervals are placeholders** (Basic ₱1,500 / Standard ₱3,500 / Full ₱8,500; due every 5,000 km or 6 mo / 10,000 km or 12 mo / 20,000 km or 24 mo). Change them in `PUT /api/packages/{id}`.
* **No double-booking**: a mechanic or a vehicle cannot have two open appointments whose time windows overlap (window = package duration: 60 / 120 / 240 min). Appointments cannot be booked in the past (15-minute walk-in grace).
* **Lifecycle**: `SCHEDULED → IN_PROGRESS → COMPLETED`, or `CANCELLED` from either open state. Starting needs an assigned mechanic and an odometer reading not lower than the last one.
* **Billing**: total = quoted package price + additional charges on procedures. Payments only after completion; cannot exceed the balance. A receipt shows the account as of its own payment.
* **Upcoming PMS schedule**: a higher package also counts as a lower one (a Full PMS resets the Basic clock). Each tier is `OK`, `DUE_SOON` (within 30 days / 500 km), `OVERDUE`, or `NEVER_SERVICED`; `recommendedPackage` is the highest overdue tier. The current odometer is the last reading recorded, so it only moves when a vehicle is checked in or updated.
* Customers with vehicles, vehicles with appointments, and mechanics with appointments cannot be deleted (mechanics: deactivate instead).

## Hosting online

Configuration is by environment variable, so the same jar runs locally and online:

| Variable | Purpose | Default |
| --- | --- | --- |
| `PORT` | HTTP port | `8080` |
| `JWT_SECRET` | **Required online.** Base64 key, at least 32 bytes (`openssl rand -base64 48`) | classroom demo key |
| `JWT_EXPIRATION_MS` | Token lifetime | `3600000` |
| `PMS_DB_PATH` | SQLite file location | `pms.db` |
| `APP_DEMO_ENABLED` | Create demo accounts/data | `true` (Dockerfile sets `false`) |
| `CORS_ALLOWED_ORIGINS` | Comma-separated front-end origins | localhost 3000/5173/8080 |
| `SHOP_NAME`, `SHOP_ADDRESS`, `SHOP_HOURS`, `SHOP_PHONE` | Shown on the home page | placeholders |
| `PAYMONGO_*`, `SEMAPHORE_*`, `SMTP_*` | Third-party keys (not used by code yet) | empty |

Before going live: set `JWT_SECRET`, set `APP_DEMO_ENABLED=false`, serve over HTTPS, and put the SQLite file on a persistent disk/volume.
With demo accounts off, create the first owner by registering, then promoting that user in the database (or run once with demo on, change the passwords, then turn it off).
A `Dockerfile` is included (`docker build -t pms . && docker run -p 8080:8080 -v pms-data:/data -e JWT_SECRET=... pms`). It has not been built yet.
SQLite suits a single-shop deployment on one server; it is not for multiple app instances.

## Project layout (same shape as the todos starter)

```
src/main/java/com/iacademy/pms/
  config/      SecurityConfig, JwtAuthenticationFilter, SwaggerConfig, CatalogSeeder, DemoDataConfig, ClockConfig
  controller/  one REST controller per area (Swagger tags are numbered in workflow order)
  service/     business rules (AppointmentService is the centre)
  repository/  Spring Data JPA interfaces
  entity/      Customer, Vehicle, ServicePackage, ServiceItem, Mechanic, Appointment,
               InspectionResult, MaintenanceProcedure, Payment, User (+ enums)
  request/     validated request DTOs        response/  response DTOs (no entities leak out)
  exception/   consistent JSON errors        util/      mapping, money and error helpers
src/test/java/com/iacademy/pms/   AuthSecurityTests, PmsWorkflowTests (real SQLite, full booking-to-receipt flow)
```
