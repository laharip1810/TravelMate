# Architecture

TravelMate is a **single Spring Boot application** (REST API) plus a **single-page React application**, backed by one
**PostgreSQL** database. No message brokers, caches, microservices or payment services.

```
 Browser (React SPA, Render Static Site)
   │  HTTPS JSON, Authorization: Bearer <JWT>
   ▼
 Spring Boot API (Render Docker Web Service, port $PORT)
   ├─ Security filter chain (JWT, CORS, role + trip-permission checks)
   ├─ Controllers  →  Services  →  Repositories (Spring Data JPA / Hibernate)  →  PostgreSQL (Flyway)
   ├─ Scheduler (hourly reminders, booking reminders, token cleanup)
   └─ GeminiClient ──► Google Gemini API (optional; key only on the server)

 Browser also loads directly:  OpenStreetMap tiles · Wikipedia page-summary API for photos · Google Maps (links only)
```

## Backend (`backend/src/main/java/com/travelmate`)

| Package | Responsibility |
|---|---|
| `controller`, `controller.admin` | REST endpoints, request validation (`@Valid`), no business logic |
| `service`, `service.impl` | Business rules: trips, itinerary conflicts, bookings, budgets, splitting, recommendations, imports, AI |
| `repository`, `repository.spec` | Spring Data repositories; JPA Criteria `Specification`s for search filters |
| `entity`, `entity.enums` | JPA entities mapped to the Flyway schema |
| `dto`, `mapper` | Request/response records; entities are never returned directly |
| `security` | JWT creation/validation, revocation on logout, `UserPrincipal`, JSON 401/403 handlers |
| `config` | `AppProperties` (all `app.*` settings), security, CORS, OpenAPI, `DATABASE_URL` → JDBC conversion |
| `integration.gemini` | Thin HTTP client for Gemini `generateContent` |
| `scheduler` | `@Scheduled` maintenance jobs (can be disabled with `SCHEDULING_ENABLED=false`) |
| `config.DemoDataSeeder` | Demo trips for the demo traveller on first start (`DEMO_SEED_TRIPS`) |
| `util` | `MapLinks` (Google Maps URLs), `SeasonUtils`, `CsvParser`, `MoneyUtils`, `GeoUtils` |
| `exception` | Typed exceptions + `GlobalExceptionHandler` → consistent JSON errors |

Key rules implemented in services:

* **Trip permissions** (`TripAccessService`): OWNER > MEMBER (edit) > VIEWER (read). Non-members receive 404.
* **Itinerary conflicts** (`ItineraryService`): items on the same day overlap when `start < otherEnd && otherStart < end`;
  touching times (10:00-11:00 and 11:00-12:00) are allowed.
* **Booking records** (`BookingRecordService`): manual records only; status changes notify the trip; can create an
  itinerary item or an expense; no reservation or payment code exists.
* **Budgets & splitting** (`ExpenseServiceImpl`, `SplitCalculator`): `BigDecimal` throughout; converts with stored
  rates; warnings at 80 % and 100 %; greedy debt simplification for "who owes whom".
* **Recommendations** (`RecommendationEngine`): weighted score from interest match, budget fit (unknown cost is not
  penalised as free), duration, season and popularity; reasons are returned with each result.
* **Destination search** (`DestinationService`): database filters (state, district, category, budget, text) plus
  month/season, duration and style filters; state pages build a nearest-neighbour suggested route.
* **Maps** (`MapLinks`, `MapService`): Google Maps URLs (`/maps/search/?api=1`, `/maps/dir/?api=1` with up to
  8 waypoints) - no routing API or key.
* **Import** (`ImportService`): CSV/JSON upsert with per-row errors and dry run.

## Frontend (`frontend/src`)

| Folder | Contents |
|---|---|
| `api/` | Axios client (base URL from `VITE_API_BASE_URL`, JWT header, error normalisation) and one module per resource |
| `context/` | Auth, public config, toasts |
| `components/layout` | Public header/footer; signed-in **top navigation** with sections Discover · My Trips · Itineraries · Maps · Saved Places · Budget & Expenses · Group Travel, notification bell, user menu; mobile bottom tab bar + "More" sheet; floating AI button |
| `components/trips` | Postcard destination cards, state cards, trip "passes", trip workspace header with contextual tabs |
| `components/media` | `WikiImage` (credited Wikimedia photo or illustrated fallback), map link buttons |
| `components/maps` | React Leaflet map with destination / attraction / stay / itinerary markers |
| `pages/public` | Landing, Explore, States, State page, Destination guide, About, auth, 404 |
| `pages/app` | Dashboard ("travel journal"), trips, trip workspace (overview, itinerary timeline/planner/calendar/map, bookings, budget, expenses, split, group, map), activities, stays, transport, bookings, maps hub, saved, AI concierge, notifications, profile, settings |
| `pages/admin` | Admin console with tabs |
| `styles/` | Design tokens and CSS: midnight navy, warm ivory, muted teal, forest green, sand, gold; DM Serif Display + Manrope |

Routing: public pages at `/`, `/explore`, `/states/:slug`, `/destinations/:slug`; the signed-in app under `/app/*`;
admin under `/admin/*`. Guards redirect to login and back.

## Security

* Passwords: BCrypt. Tokens: HS256 JWT (`JWT_SECRET` ≥ 32 bytes), revocable on logout.
* Stateless sessions; CSRF disabled (no cookies are used for auth). CORS limited to `CORS_ALLOWED_ORIGINS`.
* Public: GET on catalogue, maps, config and avatars; everything else requires a token; `/api/admin/**` requires ADMIN.
* Secrets come only from environment variables (`.env` locally, Render env vars in production). The Gemini key never
  reaches the browser; `VITE_*` variables are public by design and contain no secrets.
* Uploads: avatars ≤ 2 MB (image types only); imports ≤ 5 MB / 5000 rows.

## Configuration flow

`application.yml` reads environment variables with safe local defaults; an optional `.env` file is imported for local
development. On Render, `PORT` is injected and the database settings come from the managed database
(`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`), or alternatively a single `DATABASE_URL`.
