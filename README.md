# TravelMate - India Edition

**Smart travel planning for India.** Discover real places across all 28 states and 8 union territories, plan trips
day by day, keep every ticket and hotel booking record in one place, track budgets and expenses in INR (and other
currencies), split costs with friends, and ask TravelMate AI (Google Gemini) for itineraries and ideas.

TravelMate is a **planner, not a booking agent**: it never takes payments or makes reservations. You book with IRCTC,
an airline, a bus operator or a hotel and record the reference (PNR, booking ID) in TravelMate.

| | |
|---|---|
| Frontend | React 18, Vite 5, JavaScript, React Router 6, Axios, plain CSS design system, Recharts, Lucide icons, React Leaflet + OpenStreetMap |
| Backend | Java 17+, Spring Boot 3.3 (Web, Data JPA/Hibernate, Security, Validation, Actuator), JWT (jjwt), Maven, Flyway, springdoc OpenAPI |
| Database | PostgreSQL 14+ (H2 in PostgreSQL mode for automated tests only) |
| Integrations | Google Gemini API (backend only, optional), OpenStreetMap tiles, Google Maps URLs (no API key), Wikipedia/Wikimedia images (runtime, credited) |
| Hosting | Render: Static Site + Docker Web Service + managed PostgreSQL (`render.yaml` Blueprint) |

Not used: payment gateways, Redis, MySQL, Docker Compose, microservices.

---

## Contents

1. [Features](#features)
2. [Quick start on Windows + VS Code](#quick-start-on-windows--vs-code)
3. [Demo accounts](#demo-accounts)
4. [Demo data vs live information](#demo-data-vs-live-information)
5. [Project structure](#project-structure)
6. [Deploying to Render](#deploying-to-render)
7. [Documentation index](#documentation-index)

## Features

**Discover India** - 253 curated real destinations, 822 attractions and 869 activities covering every state and UT
(at least 3 places each; Telangana has 12 including Hyderabad, Warangal, Ramappa Temple, Laknavaram Lake, Bogatha
Waterfalls and Ananthagiri Hills). Search and filter by state/UT, district, category, estimated budget, month/season,
trip length and travel style; sort by popularity, cost or name. Every state has its own page with districts, a map,
category filters and a suggested route that opens in Google Maps. Destination pages read like travel guides:
attractions with directions, signature experiences, nearby places, stays, tips and the data source.

**Maps** - OpenStreetMap via React Leaflet for destinations, attractions, stays and trip stops; "Get directions",
"Open in Google Maps", "Explore nearby" and per-day "Day route" links use Google Maps URLs - no API key needed.

**Trips & itineraries** - multiple trips (PLANNING / UPCOMING / ONGOING / COMPLETED / CANCELLED), edit, archive,
duplicate, delete, history. Day-wise itinerary with a timeline view, drag-and-drop planner (reorder and move between
days), times, locations, costs, notes, completion ticks, and **overlap detection** (adjacent activities allowed).

**Activities & recommendations** - 13 categories (Sightseeing, Adventure, Nature, Beaches, Heritage, Temples, Food,
Shopping, Family, Wildlife, Museums, Cultural, Relaxation); a scoring engine using interests, budget, trip length,
destination and season.

**Stays, transport & booking records** - curated well-known stays with price *tiers* (not prices), travellers can add
their own; transport provider links (IRCTC, redBus, ixigo...) for any route; booking records with status
PLANNED / CONFIRMED / CANCELLED / COMPLETED, references, provider links, "add to itinerary" and "record as expense".

**Budget, expenses & splitting** - trip budget and category allocations, expenses in any of 11 currencies (original
amount and currency kept, converted with admin-managed rates), utilisation charts, warnings at 80 % and 100 %, equal or
custom splits, "who owes whom" with simplified debts, and recorded settlements. All money uses `BigDecimal`.

**Group travel** - invite by email, accept/decline, OWNER / MEMBER / VIEWER roles enforced in the backend, shared
itinerary, group notes/comments.

**TravelMate AI** - concierge chat through the backend using Google Gemini, with conversation history, suggested
questions and trip context. Without a key (or if Gemini fails) it answers from TravelMate's own data with an offline
planner (packing lists, budgets, best time, "places to visit in <state>", day plans) and says so.

**Also** - notifications (trip and itinerary reminders, invitations, expense updates, budget warnings, booking status,
suggestions; read/unread), profile with photo, preferences, saved places and travel history, and an admin console
(users, states/UTs, destinations, attractions, activities, stays, transport, CSV/JSON bulk import, currency rates,
review moderation, analytics).

## Quick start on Windows + VS Code

Full walkthrough with screenshots-in-words and fixes: **[docs/LOCAL_SETUP_WINDOWS.md](docs/LOCAL_SETUP_WINDOWS.md)**.

### 1. Install the prerequisites (once)

Open **PowerShell** and run:

```powershell
winget install EclipseAdoptium.Temurin.17.JDK
winget install OpenJS.NodeJS.LTS
winget install PostgreSQL.PostgreSQL.17
winget install Microsoft.VisualStudioCode
```

Close and reopen PowerShell, then check: `java -version` (17 or newer), `node -v` (20 or newer), `psql --version`.
If `psql` is not found, add `C:\Program Files\PostgreSQL\17\bin` to PATH (see the setup guide). Maven is optional:
`backend\mvnw.cmd` downloads it automatically the first time.

### 2. Create the database (once)

```powershell
cd C:\path\to\TravelMate
psql -U postgres -f database\create_database.sql
```

(Enter the `postgres` password you chose during installation.) This creates user `travelmate` / password
`travelmate` and database `travelmate`. Tables and data are created by Flyway on first backend start.

### 3. Configure environment files (once)

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\setup.ps1
```

This copies `.env.example` to `.env`, `frontend\.env.example` to `frontend\.env`, and installs frontend packages.
Optionally put your Gemini key in `.env` (`GEMINI_API_KEY=...`) - see [docs/GEMINI_SETUP.md](docs/GEMINI_SETUP.md).

### 4. Run it (two terminals in VS Code: Terminal > Split Terminal)

```powershell
# Terminal 1 - API on http://localhost:8080 (first run downloads dependencies, 2-5 minutes)
.\scripts\start-backend.ps1

# Terminal 2 - web app on http://localhost:5173
.\scripts\start-frontend.ps1
```

Open **http://localhost:5173**, click **Sign in**, then **Use traveller** or **Use admin**.
API docs: http://localhost:8080/swagger-ui.html - health: http://localhost:8080/actuator/health

### 5. Run the tests

```powershell
.\scripts\run-tests.ps1
```

## Demo accounts

Created by Flyway migration `V3` (change or disable them before a public launch):

| Role | Email | Password |
|---|---|---|
| Admin | admin@travelmate.com | Admin@123 |
| Traveller (sample trips, bookings, expenses) | demo@travelmate.com | Demo@123 |
| Group members | priya@travelmate.com, arjun@travelmate.com, sara@travelmate.com | Demo@123 |

With `DEMO_SEED_TRIPS=true` the demo traveller gets sample trips (North Goa with a group, Hyderabad, Jaipur,
a Kerala invitation, a Singapore trip in SGD) on first start.

## Demo data vs live information

TravelMate is honest about what it knows:

| Information | What TravelMate shows | Live? |
|---|---|---|
| Destinations, attractions | Curated real places with descriptions and a source link (usually Wikipedia) | No - a starter catalogue, **not every tourist place in India**; admins add more by import |
| Coordinates | Approximate; marked as such; directions use Google Maps by name/coordinates | Directions open in Google Maps (live there) |
| Daily budgets, activity costs | Labelled **estimates** (budget tiers ~₹2,000 / ₹3,500 / ₹6,000 per person per day) | No |
| Opening hours, entry fees, official websites | Shown **only** when entered/verified; otherwise "check locally" | No |
| Photos | Loaded at runtime from the place's Wikipedia article (Wikimedia Commons), credited; illustrated fallback if none | Fetched live from Wikipedia |
| Hotels | Well-known properties with a price *tier* and typical range for that tier, plus search links | No prices or availability |
| Transport | Links to provider websites for your route | No live availability, fares or PNR status |
| Exchange rates | Admin-managed; seeded values are labelled **demo rates dated 2026-12-01** | No |
| Booking records | What *you* recorded after booking elsewhere | No - TravelMate never books or charges |
| TravelMate AI | Suggestions and estimates from Gemini (or the offline planner) | Gemini is live; its facts are not verified |

See [docs/DATA_SOURCES_AND_IMPORT.md](docs/DATA_SOURCES_AND_IMPORT.md).

## Project structure

```
TravelMate/
├─ backend/            Spring Boot API (Dockerfile for Render, mvnw/mvnw.cmd)
│  └─ src/main/resources/db/migration/   Flyway V1 schema, V2 India catalogue, V3 reference data + demo users
├─ frontend/           React + Vite app
├─ database/           create/reset scripts, seed source data, import samples
├─ docs/               architecture, database, API, setup, Gemini, data, Render, troubleshooting, testing
├─ postman/            Postman collection + local environment
├─ scripts/            setup / start / test scripts (PowerShell + bash), data/build_seed.py
├─ .env.example        backend environment template (copy to .env - never commit .env)
├─ render.yaml         Render Blueprint (database + API + static site)
└─ README.md
```

## Deploying to Render

Short version (full guide with free-tier caveats: **[docs/RENDER_DEPLOYMENT.md](docs/RENDER_DEPLOYMENT.md)**):

1. Push the project to GitHub.
2. Render Dashboard > **New > Blueprint** > select the repo (uses `render.yaml`). This creates the PostgreSQL
   database, the `travelmate-api` Docker web service and the `travelmate-web` static site.
3. When asked for values: leave `GEMINI_API_KEY` empty for now if you like; set `FRONTEND_URL` and
   `CORS_ALLOWED_ORIGINS` to the static site URL (e.g. `https://travelmate-web.onrender.com`) and `VITE_API_BASE_URL`
   to the API URL (e.g. `https://travelmate-api.onrender.com`). If you don't know the URLs yet, deploy, copy them from
   the dashboard, set the variables and redeploy (the static site must be **rebuilt** after changing `VITE_API_BASE_URL`).
4. Open `https://<api>/actuator/health` (expect `UP`), then the site, and log in with a demo account.
5. Add `GEMINI_API_KEY` to the API service and check the AI page shows "Gemini connected".

Render's free plans are for trying things out: the free web service sleeps after 15 minutes without traffic (first
request then takes about a minute) and a free PostgreSQL database expires 30 days after creation. Use paid plans for
anything you need to keep.

## Documentation index

| Document | Contents |
|---|---|
| [docs/LOCAL_SETUP_WINDOWS.md](docs/LOCAL_SETUP_WINDOWS.md) | Step-by-step Windows + VS Code setup, PowerShell commands |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Layers, packages, request flow, security, design system |
| [docs/DATABASE.md](docs/DATABASE.md) | Tables, relationships, indexes, migrations |
| [docs/API.md](docs/API.md) | Every endpoint with access rules |
| [docs/GEMINI_SETUP.md](docs/GEMINI_SETUP.md) | Getting and configuring a Gemini key; fallback behaviour |
| [docs/DATA_SOURCES_AND_IMPORT.md](docs/DATA_SOURCES_AND_IMPORT.md) | Data quality rules, sources, bulk import |
| [docs/RENDER_DEPLOYMENT.md](docs/RENDER_DEPLOYMENT.md) | Blueprint + manual deployment, env vars, limits |
| [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md) | Common errors and fixes |
| [docs/TESTING.md](docs/TESTING.md) | Test suites and what they cover |
| [database/README.md](database/README.md) | Database scripts, seed data, backups |
