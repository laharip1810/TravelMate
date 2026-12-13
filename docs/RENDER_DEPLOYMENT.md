# Deploying TravelMate to Render

Target layout:

| Render resource | What runs there | Defined in `render.yaml` as |
|---|---|---|
| **PostgreSQL** (managed) | The database | `travelmate-db` |
| **Web Service** (Docker runtime) | Spring Boot API, built from `backend/Dockerfile` | `travelmate-api` |
| **Static Site** | React build (`frontend/dist`) with SPA rewrite to `index.html` | `travelmate-web` |

No Redis, payment keys or Docker Compose are involved. Render has no native Java runtime, so the API uses the
included Dockerfile (multi-stage Maven build → Java 17 runtime).

## Before you start: costs and free-tier limits

`render.yaml` uses `plan: free` for the database and the API so a demo costs nothing to start, but **free resources
are not meant for production and are not permanently free in every respect**. As documented by Render (check
https://render.com/docs/free for the current rules before relying on them):

* **Cold starts** - a free web service spins down after 15 minutes without inbound traffic. The next request wakes it,
  which takes about a minute (Render shows a loading page). The first API call after idling, including login, can
  therefore be slow. Spring Boot's own start-up adds to this on a small instance.
* **Free instance hours** - each workspace gets a monthly allowance of free instance hours (750 at the time of
  writing) shared by all free web services. Free services may also be restarted at any time.
* **No persistent local disk** - files written to the service's filesystem are lost on spin-down or redeploy.
  TravelMate stores everything (including profile photos) in PostgreSQL, so this does not lose data.
* **Free PostgreSQL expires** - a free Render Postgres database expires **30 days after creation** (with a short grace
  period to upgrade before it is deleted), is limited to 1 GB, has no backups, and only one free database is allowed per
  workspace. For anything you want to keep, use a paid database plan or export regularly (`pg_dump`).
* **Memory** - small instances have little RAM; the Dockerfile sets conservative JVM options (`JAVA_OPTS`). If the
  service is killed for memory, use a larger instance type.
* **Static sites** are free to host but count towards bandwidth / build-minute allowances.

To upgrade later, change `plan:` in `render.yaml` (e.g. `starter`, `basic-256mb` for Postgres) or change the instance
type in the dashboard.

## Deployment sequence (Blueprint - recommended)

### 1. Push the project to GitHub

```powershell
cd C:\Projects\TravelMate
git init
git add .
git commit -m "TravelMate India Edition"
git branch -M main
git remote add origin https://github.com/<you>/travelmate.git
git push -u origin main
```

Check that `.env` was **not** committed (`git ls-files | Select-String "\.env$"` should print nothing).

### 2-5. Create the database, API and static site

1. Sign in at https://dashboard.render.com and connect your GitHub account.
2. **New > Blueprint**, pick the repository. Render reads `render.yaml` and lists `travelmate-db`, `travelmate-api`
   and `travelmate-web`.
3. Render asks for the variables marked `sync: false`. The service URLs are normally
   `https://travelmate-api.onrender.com` and `https://travelmate-web.onrender.com`, but Render adds a suffix when a name
   is taken - if unsure, leave them empty now and fill them in after step 4.
   * `FRONTEND_URL` = static site URL, e.g. `https://travelmate-web.onrender.com` (no trailing slash)
   * `CORS_ALLOWED_ORIGINS` = the same URL (comma-separate several, e.g. a custom domain)
   * `GEMINI_API_KEY` = your key, or empty
   * `VITE_API_BASE_URL` (static site) = API URL **without** `/api`, e.g. `https://travelmate-api.onrender.com`
4. **Apply**. Render creates the database first, then builds the API image (first build ~5-10 minutes: Maven
   downloads dependencies) and the static site.

The Blueprint wires the database to the API through `fromDatabase` (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`,
`DB_PASSWORD` - the internal connection, never exposed publicly), generates a random `JWT_SECRET`, and sets the health
check to `/actuator/health`. Spring Boot listens on Render's `PORT` (`server.port=${PORT:8080}`).

### 6. Set the frontend API URL (and CORS) if you skipped it

1. Copy the API URL from the `travelmate-api` page and the site URL from `travelmate-web`.
2. `travelmate-api` > **Environment**: set `FRONTEND_URL` and `CORS_ALLOWED_ORIGINS` to the site URL > Save (redeploys).
3. `travelmate-web` > **Environment**: set `VITE_API_BASE_URL` to the API URL > Save, then
   **Manual Deploy > Clear build cache & deploy**. Vite embeds `VITE_*` values **at build time**, so the site must be
   rebuilt after any change.

### 7. Test the deployed application

1. `https://<api>/actuator/health` → `{"status":"UP"}` (first call after idle may take ~1 minute).
2. `https://<api>/api/states` → 36 entries (proves Flyway ran: schema + catalogue + demo users).
3. Open the site, browse **States & UTs → Telangana**, open a destination, click **Get directions** (Google Maps opens).
4. Sign in with `demo@travelmate.com` / `Demo@123`; open a trip, add an itinerary item and an expense.
5. Reload a deep link such as `/app/trips` - it must load (SPA rewrite rule).
6. Browser dev tools → Network: API calls go to your API URL, not `localhost`, and there are no CORS errors.

### 8. Verify Gemini

1. `travelmate-api` > Environment > `GEMINI_API_KEY` set > redeploy.
2. `https://<api>/api/config/public` → `"geminiConfigured": true`.
3. Site → **TravelMate AI** → panel says *Gemini connected*; ask "Plan a four-day trip to Kerala".
   If replies say "offline planner", check the API logs for the Gemini error (see [GEMINI_SETUP.md](GEMINI_SETUP.md)).

### After deployment

* **Change the demo passwords** (or disable the demo accounts in Admin > Users) before sharing the URL publicly, and
  set `DEMO_SEED_TRIPS=false` if you don't want sample trips.
* Schema changes: add a new Flyway migration; it runs on the next deploy.
* Backups: paid Render Postgres plans include backups; otherwise use `pg_dump` with the **External Database URL**
  (add your IP to the database's access control list first).

## Manual setup (without the Blueprint)

1. **New > Postgres**: name `travelmate-db`, database `travelmate`, user `travelmate`, choose a plan and the same
   region you'll use for the API. Copy the **Internal Database URL**.
2. **New > Web Service** → repo → Language/Runtime **Docker**; Dockerfile path `./backend/Dockerfile`, Docker build
   context `./backend`; health check path `/actuator/health`. Environment variables:

   | Key | Value |
   |---|---|
   | `DATABASE_URL` | Internal Database URL from step 1 (converted to JDBC automatically) |
   | `JWT_SECRET` | 32+ random characters (e.g. output of `[guid]::NewGuid().ToString("N") + [guid]::NewGuid().ToString("N")`) |
   | `FRONTEND_URL`, `CORS_ALLOWED_ORIGINS` | your static site URL |
   | `GEMINI_API_KEY` | optional |
   | `REPORTING_CURRENCY` | `INR` |

3. **New > Static Site** → repo → Root directory `frontend`, build command `npm ci && npm run build`, publish
   directory `dist`; env var `VITE_API_BASE_URL` = API URL; **Redirects/Rewrites**: source `/*`, destination
   `/index.html`, action **Rewrite**.

## Environment variable reference (API)

| Variable | Required | Notes |
|---|---|---|
| `PORT` | set by Render | API listens on it |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | yes (or `DATABASE_URL` / `DB_URL`) | Blueprint fills these from the database |
| `DATABASE_URL` | alternative | `postgres://` or `postgresql://` URL |
| `JWT_SECRET` | yes | ≥ 32 characters; Blueprint generates one |
| `FRONTEND_URL` | recommended | The site URL; used as the CORS origin when `CORS_ALLOWED_ORIGINS` is empty |
| `CORS_ALLOWED_ORIGINS` | yes | Comma-separated origins allowed to call the API |
| `GEMINI_API_KEY`, `GEMINI_MODEL` | optional | See GEMINI_SETUP.md |
| `DEMO_SEED_TRIPS` | optional | `true` creates sample trips for the demo user once |
| `REPORTING_CURRENCY` | optional | Dashboard totals currency (default INR) |
| `DB_POOL_SIZE` | optional | Default 5 - keep small on small databases |
| `SCHEDULING_ENABLED` | optional | `false` disables hourly reminder jobs |
| `LOG_LEVEL` | optional | `INFO` / `DEBUG` for `com.travelmate` |

Static site: `VITE_API_BASE_URL` (build time, public - never put secrets in `VITE_*` variables).

## Troubleshooting on Render

| Symptom | Cause / fix |
|---|---|
| API deploy fails health check | Look at the logs: usually database variables missing or the database not ready - redeploy once the database is "Available" |
| `FlywayValidateException` | An applied migration was edited; restore the original file and add a new `V4__...` instead |
| Site loads but login says "network error" | `VITE_API_BASE_URL` wrong/empty (rebuild the site), or API asleep - wait ~1 minute and retry |
| CORS error in browser console | `CORS_ALLOWED_ORIGINS` doesn't exactly match the site origin (scheme + host, no trailing slash) |
| 404 when refreshing `/app/...` | Static site rewrite `/*` → `/index.html` missing |
| Data gone after a month | Free Postgres expired - upgrade the database plan before 30 days |
| Service restarts with exit code 137 | Out of memory - use a larger instance or lower `-XX:MaxRAMPercentage` in `JAVA_OPTS` |
