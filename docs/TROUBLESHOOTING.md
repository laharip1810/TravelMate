# Troubleshooting

Render-specific problems are covered at the end of [RENDER_DEPLOYMENT.md](RENDER_DEPLOYMENT.md); Gemini problems in
[GEMINI_SETUP.md](GEMINI_SETUP.md).

## Tools and PATH (Windows)

**`java` / `node` / `npm` / `psql` is not recognized** - close *all* terminals and VS Code and reopen them (PATH
changes only apply to new windows). Still missing? Add the `bin` folder via *Start → "Edit the system environment
variables" → Environment Variables → Path*:
`C:\Program Files\Eclipse Adoptium\jdk-17...\bin`, `C:\Program Files\nodejs`, `C:\Program Files\PostgreSQL\17\bin`.

**`JAVA_HOME is not defined correctly`**

```powershell
setx JAVA_HOME "C:\Program Files\Eclipse Adoptium\jdk-17.0.13.11-hotspot"   # use your actual folder
```

Open a new terminal afterwards.

**"running scripts is disabled on this system"** - for the `.ps1` helpers either run
`powershell -ExecutionPolicy Bypass -File .\scripts\setup.ps1`, or allow local scripts once:
`Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`. `mvnw.cmd` is a batch file and is not affected.

**`mvnw.cmd` cannot download Maven (proxy / firewall)** - install Maven manually from
https://maven.apache.org/download.cgi, unzip (e.g. `C:\Tools\apache-maven-3.9.9`), add its `bin` to PATH, check
`mvn -v`. `mvnw.cmd` then uses it. Corporate proxy: configure `%USERPROFILE%\.m2\settings.xml` with your proxy.

**Maven: `release version 17 not supported`** - Maven is using an older JDK. `java -version` and `mvn -v` must both
show 17+; fix `JAVA_HOME`.

## PostgreSQL

**`Connection to localhost:5432 refused`** - PostgreSQL isn't running. *Services* app → `postgresql-x64-17` → Start,
or in an admin PowerShell: `Get-Service postgresql* | Start-Service`. Check `DB_HOST`/`DB_PORT` in `.env`.

**`password authentication failed for user "travelmate"`** - the password in `.env` doesn't match the database:

```powershell
psql -U postgres -c "ALTER ROLE travelmate WITH PASSWORD 'travelmate';"
```

**`database "travelmate" does not exist`** - run `psql -U postgres -f database\create_database.sql`.

**`role "travelmate" already exists`** when re-running the create script - harmless; the role is already there. Use
`reset_database.sql` to start over.

**`permission denied for schema public`** - the database must be owned by `travelmate` (the create script does this).
Fix an existing one: `psql -U postgres -c "ALTER DATABASE travelmate OWNER TO travelmate;"` then
`psql -U postgres -d travelmate -c "ALTER SCHEMA public OWNER TO travelmate;"`.

**`psql: ... password authentication failed for user "postgres"`** - use the superuser password chosen during
installation (pgAdmin can reset it), or run `psql` as `-U <your Windows user>` if that's how it was installed.

## Backend start-up

**`FlywayValidateException: Validate failed: Migration checksum mismatch`** - an already-applied migration file
changed (e.g. you regenerated `V2` after the first start). Locally: `psql -U postgres -f database\reset_database.sql`
and restart. In production: restore the original file and put changes in a new migration.

**`Port 8080 was already in use`** - another process uses it:
`Get-NetTCPConnection -LocalPort 8080 | Select OwningProcess` then `Stop-Process -Id <pid>`; or set `PORT=8081` in
`.env` and `VITE_BACKEND_URL=http://localhost:8081` in `frontend\.env`.

**`JWT_SECRET must be at least 32 bytes long`** - set a longer `JWT_SECRET` in `.env`.

**Lombok / "cannot find symbol getXxx" in VS Code only** - the command-line build works but the editor shows errors:
install the *Extension Pack for Java* (includes Lombok support), then *Java: Clean Java Language Server Workspace*.

**Changes in `.env` ignored** - restart the backend. Real environment variables win over `.env`; check
`Get-ChildItem Env:DB_*` for leftovers.

## Frontend

**`npm install` fails with `EACCES`/`EPERM`** - close VS Code windows that lock `node_modules`, delete
`frontend\node_modules` and run `npm install` again. Behind a proxy: `npm config set proxy http://...`.

**Login shows "Cannot reach the TravelMate server"** - the backend isn't running on the port in `VITE_BACKEND_URL` (default
8080), or it's still starting. Check http://localhost:8080/actuator/health.

**Port 5173 in use** - Vite picks the next free port and prints it; or set `VITE_PORT` in `frontend\.env`. If you use
another port, add it to `CORS_ALLOWED_ORIGINS` only if you set `VITE_API_BASE_URL` (the dev proxy avoids CORS).

**Blank page after `npm run preview`** - `VITE_API_BASE_URL` is required for a production build that is not served
behind the dev proxy: `$env:VITE_API_BASE_URL="http://localhost:8080"; npm run build; npm run preview`, and add
`http://localhost:4173` to `CORS_ALLOWED_ORIGINS`.

## Features

**Photos show illustrated cards instead of pictures** - photos are loaded from Wikipedia in the browser. Ad blockers,
school/office networks or being offline can block `en.wikipedia.org` / `upload.wikimedia.org`; the illustrated
fallback is expected then. Some places simply have no lead image on Wikipedia.

**Map is grey** - OpenStreetMap tiles are blocked or offline. Google Maps links still work. A different tile server
can be set with `MAP_TILE_URL` (respect its usage policy).

**TravelMate AI always uses the offline planner** - see [GEMINI_SETUP.md](GEMINI_SETUP.md).

**Expense conversion looks wrong** - rates are admin-managed demo values, not live. Update them in
*Admin > Currency rates*; existing expenses keep the rate used when they were recorded.

**"Itinerary conflict" warning** - two items on the same day overlap. Touching times (ending 11:00, next starting
11:00) are fine; adjust times or move one to another day.

**Invited friend doesn't see the trip** - they must register/log in with the invited email address and accept the
invitation under *Group Travel* (or the dashboard banner).

**Bulk import rejected rows** - the result table lists row numbers and reasons (unknown `state_code`, missing
coordinates, invalid category...). Use **Dry run** until it reports 0 errors. See
[DATA_SOURCES_AND_IMPORT.md](DATA_SOURCES_AND_IMPORT.md).

## Tests

**Backend tests fail to download dependencies** - same fix as Maven downloads above; tests themselves need no
database or internet.

**Frontend tests: `Cannot find module`** - run `npm install` (or `npm ci`) in `frontend` first.
