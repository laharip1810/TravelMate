# Running TravelMate locally on Windows with VS Code

Everything runs natively: PostgreSQL, the Spring Boot API and the Vite dev server. No Docker, Redis or payment
accounts are needed. Expect about 20 minutes the first time (mostly downloads).

## 1. Prerequisites

| Tool | Version | Install (PowerShell) | Check |
|---|---|---|---|
| Java JDK | 17 or newer (17/21 tested) | `winget install EclipseAdoptium.Temurin.17.JDK` | `java -version` |
| Node.js | 20 LTS or newer | `winget install OpenJS.NodeJS.LTS` | `node -v`, `npm -v` |
| PostgreSQL | 14 or newer (17 recommended) | `winget install PostgreSQL.PostgreSQL.17` | `psql --version` |
| VS Code | latest | `winget install Microsoft.VisualStudioCode` | - |
| Maven | optional | `backend\mvnw.cmd` downloads Maven 3.9.9 on first use | `mvn -v` |
| Git | optional | `winget install Git.Git` | `git --version` |

If `winget` can't find the PostgreSQL package, use the EDB installer from https://www.postgresql.org/download/windows/.
During installation remember the password you give the **postgres** superuser and keep port **5432**.

**Close and reopen PowerShell / VS Code after installing** so PATH changes apply.

`psql` not recognised? Add it for the current session, or permanently via *System > Environment Variables*:

```powershell
$env:Path += ";C:\Program Files\PostgreSQL\17\bin"
```

Recommended VS Code extensions (VS Code offers them when you open the folder, from `.vscode/extensions.json`):
Extension Pack for Java, Spring Boot Extension Pack, ESLint, and a PostgreSQL client if you like.

## 2. Open the project

1. Extract `TravelMate_India_Edition.zip`, e.g. to `C:\Projects\TravelMate`.
2. VS Code > **File > Open Folder...** > `C:\Projects\TravelMate`.
3. **Terminal > New Terminal** (PowerShell). All commands below run from the project root.

If PowerShell blocks scripts ("running scripts is disabled"), allow local scripts for your user once:

```powershell
Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
```

## 3. Create the database

```powershell
psql -U postgres -f database\create_database.sql
```

It prints `CREATE ROLE`, `CREATE DATABASE`, `GRANT`. It creates user **travelmate** with password **travelmate** and
database **travelmate**. To use another password, edit the script and `DB_PASSWORD` in `.env`.

You do **not** create tables: Flyway applies `V1__schema.sql`, `V2__india_catalogue.sql` and
`V3__reference_and_demo_users.sql` automatically on the first backend start.

## 4. Environment files

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\setup.ps1
```

The script checks prerequisites, creates `.env` (from `.env.example`) and `frontend\.env`, and runs `npm install`
in `frontend`. Manual equivalent:

```powershell
Copy-Item .env.example .env
Copy-Item frontend\.env.example frontend\.env
cd frontend; npm install; cd ..
```

Important `.env` values (the defaults work with step 3):

```ini
DB_HOST=localhost
DB_PORT=5432
DB_NAME=travelmate
DB_USERNAME=travelmate
DB_PASSWORD=travelmate
JWT_SECRET=change-me-to-a-long-random-secret-at-least-32-characters
GEMINI_API_KEY=            # optional, see docs/GEMINI_SETUP.md
```

The backend reads `.env` from the project root (or `backend\`) automatically; real environment variables override it.
`.env` is in `.gitignore` - never commit it.

## 5. Start the backend

```powershell
.\scripts\start-backend.ps1
# same as:  cd backend; .\mvnw.cmd spring-boot:run
```

First run downloads Maven dependencies (2-5 minutes). Ready when you see `Started TravelMateApplication`.
Check in a browser:

* http://localhost:8080/actuator/health -> `{"status":"UP"}`
* http://localhost:8080/api/states -> 36 states and union territories
* http://localhost:8080/swagger-ui.html -> interactive API docs

In VS Code you can instead open `backend/src/main/java/com/travelmate/TravelMateApplication.java` and click **Run**
(it runs from the project root, where `.env` lives, so the same settings apply).

## 6. Start the frontend

Second terminal (**Terminal > Split Terminal**):

```powershell
.\scripts\start-frontend.ps1
# same as:  cd frontend; npm run dev
```

Open **http://localhost:5173**. The dev server proxies `/api` to `http://localhost:8080`, so `VITE_API_BASE_URL`
stays empty locally.

## 7. Try it

1. **Sign in** > **Use traveller** (demo@travelmate.com / Demo@123) - sample trips, bookings and expenses.
2. **Discover** > Telangana > a destination > **Plan a trip here**.
3. Open the trip > **Itinerary** > add activities; try overlapping times to see the conflict warning.
4. **Budget** / **Expenses** / **Split** with the Goa group trip.
5. **TravelMate AI** > "Suggest five places to visit in Telangana".
6. Sign out, **Use admin** (admin@travelmate.com / Admin@123) > Admin console > Bulk import >
   `database\import-samples\destinations.sample.csv` with **Dry run**.

## 8. Tests and production build

```powershell
.\scripts\run-tests.ps1                # backend JUnit + frontend Vitest + production build
cd backend; .\mvnw.cmd test            # backend only (uses in-memory H2, no PostgreSQL needed)
cd frontend; npm test; npm run build   # frontend only
```

## 9. Everyday commands

| Task | Command |
|---|---|
| Stop a server | `Ctrl+C` in its terminal |
| Reset the database (all data lost) | stop backend, `psql -U postgres -f database\reset_database.sql`, start backend |
| Package the API jar | `cd backend; .\mvnw.cmd -DskipTests package` -> `backend\target\travelmate-backend.jar` |
| Run the jar | `java -jar backend\target\travelmate-backend.jar` |
| Preview the production frontend | `cd frontend; npm run build; npm run preview` |

Problems? See [TROUBLESHOOTING.md](TROUBLESHOOTING.md).
