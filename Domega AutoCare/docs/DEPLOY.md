# Deploying DOMEGA Autocare (iACADEMY PMS)

## Do you need to host it?

If the instructor only needs a **local demo**, skip hosting:

1. `.\mvnw.cmd spring-boot:run` (Windows) or `./mvnw spring-boot:run`
2. Open http://localhost:8080 (website), http://localhost:8080/app (staff app), http://localhost:8080/docs (Swagger)
3. Sign in with `admin@pms.test` / `Password123!`

Everything below is for putting it online.

## What changes online

| Setting | Local | Online |
| --- | --- | --- |
| `JWT_SECRET` | classroom key is fine | **your own key**: `openssl rand -base64 48` |
| `APP_DEMO_ENABLED` | `true` | `false` (demo accounts have a public password) |
| `APP_PRODUCTION` | `false` | `true` (the Dockerfile sets it). The app then **refuses to start** if the two rows above are wrong. |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | not needed | set for the **first** start: creates the owner account (password 8–30 chars). Ignored once an admin exists. |
| `PMS_DB_PATH` | `pms.db` | a file on a **persistent disk**, e.g. `/data/pms.db` (the Dockerfile uses this) |
| `SHOP_NAME`, `SHOP_ADDRESS`, `SHOP_HOURS`, `SHOP_PHONE` | placeholders | your real details (shown on the website and receipts) |
| `CORS_ALLOWED_ORIGINS` | localhost ports | Only needed if a **separate** front end on another domain calls the API. The built-in website and staff app are served by the same app, so they don't need it. |
| `SWAGGER_ENABLED` | `true` | optional: `false` hides `/docs` |

Don't put these in the repo. Set them as environment variables on the host (they override `.env`).

## Option A: Docker on any server

```bash
docker build -t pms .
docker volume create pms-data

docker run -d --name pms -p 8080:8080 -v pms-data:/data \
  -e JWT_SECRET="$(openssl rand -base64 48)" \
  -e ADMIN_EMAIL=owner@yourshop.ph -e ADMIN_PASSWORD='choose-a-strong-one' \
  -e SHOP_ADDRESS='…' -e SHOP_HOURS='…' -e SHOP_PHONE='…' \
  pms
```

Keep the same `JWT_SECRET` between restarts, or everyone is signed out. Save it somewhere safe instead of
generating a new one each time.

**Check that data survives a restart:** sign in, add a customer, then `docker restart pms` and check that the customer is still there.

**HTTPS:** put a reverse proxy in front. The simplest is Caddy, which gets a certificate automatically:

```
# /etc/caddy/Caddyfile
domega.example.com {
    reverse_proxy localhost:8080
}
```

The app already trusts the proxy's `X-Forwarded-*` headers (`server.forward-headers-strategy=framework`), so
redirects and Swagger stay on `https://`.

## Option B: a platform that runs a Dockerfile

Any platform that builds from a Dockerfile and gives you HTTPS (for example Render, Railway or Fly.io) works:

1. Connect the repository; it builds from the `Dockerfile`.
2. Add a **persistent disk/volume mounted at `/data`**. SQLite lives there, and without a disk the database is wiped on every deploy.
   Check whether your plan includes persistent disks; free tiers often don't.
3. Set the environment variables from the table above. The platform sets `PORT`, and the app reads it.
4. Deploy, open the site's https URL, and sign in with `ADMIN_EMAIL` / `ADMIN_PASSWORD`.

SQLite suits one shop on one server. Run a **single instance**: don't scale to several copies sharing one file.

## After the first deploy

1. Sign in at `/app` with the admin email and password.
2. **My profile → Change password**, then remove `ADMIN_PASSWORD` from the host's settings.
3. **Packages:** set your real prices and intervals.
4. **Mechanics:** add your mechanics.
5. Staff create their own accounts at `/app` → *Create an account*; give them access under **Users**.

## Backups

Everything is in the one SQLite file. Copy it while the app is stopped (or during a quiet moment):

```bash
docker cp pms:/data/pms.db ./pms-backup-$(date +%F).db
```
