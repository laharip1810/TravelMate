# Testing

```powershell
.\scripts\run-tests.ps1        # everything: backend tests, frontend tests, production frontend build
```

## Backend - JUnit 5, Spring Boot Test, MockMvc (90 tests)

```powershell
cd backend
.\mvnw.cmd test
```

Integration tests start the whole application against **H2 in PostgreSQL mode** and apply the **real Flyway
migrations** (schema, 253-destination catalogue, demo users), so no PostgreSQL server is needed. Scheduling is
disabled in the `test` profile and Gemini is replaced by a mock, so no external calls are made.

| Test class | Covers |
|---|---|
| `integration/AuthIntegrationTest` (8) | Register, login, profile update, duplicate email, weak password, wrong password, 401 without token, logout revocation, public catalogue |
| `integration/AuthorizationIntegrationTest` (5) | Admin-only APIs, seeded admin, admin destination CRUD, non-members get 404, VIEWER read-only vs MEMBER/OWNER |
| `integration/IndiaCatalogIntegrationTest` (8) | 36 states/UTs each with ≥3 places, Telangana page (12 places, districts, route URL), honest unverified facts, search filters (state, category, budget, season, sort), transport links only, CSV/JSON import with row errors, user-contributed stays, admin state editing |
| `integration/TripItineraryIntegrationTest` (4) | Trip CRUD/duplicate/archive, invalid dates, itinerary conflicts + adjacency + reorder/move/complete, recommendation reasons |
| `integration/BookingRecordIntegrationTest` (2) | Booking record lifecycle (statuses, add to itinerary, record expense, notifications), validation and privacy |
| `integration/ExpenseSplitIntegrationTest` (3) | 4-member group, equal/custom splits, multiple payers, partial settlements, balances; USD→INR with labelled demo rate; budget tracking |
| `integration/FeaturesIntegrationTest` (5) | Demo dashboard, AI fallback + conversation privacy, reviews/favourites/notifications, maps links and straight-line distance, offline India planner |
| `integration/GeminiIntegrationTest` (2) | Gemini success is returned and labelled; Gemini failure falls back to the offline planner |
| `unit/SplitCalculatorTest` (8) | Equal, selected, custom (incl. foreign currency) splits, payers, settlements, debt simplification |
| `unit/RecommendationEngineTest` (6) | Interest matching, time/distance limits, budget preference, bounded scores, unknown costs |
| `unit/CurrencyServiceTest` (6) | Conversion through USD, identity, DEMO/MANUAL labelling, unsupported currencies |
| `unit/GeoUtilsTest` (6), `MapLinksTest` (4), `ScheduleConflictTest` (4), `MoneyUtilsTest` (3), `SeasonUtilsTest` (3), `CsvParserTest` (3), `DatabaseUrlTest` (2), `TripStatusTest` (2) | Distances, Google Maps URL building, overlap rules, money rounding, season parsing, CSV parsing, Render `DATABASE_URL` conversion, automatic trip status |

## Frontend - Vitest + Testing Library (36 tests)

```powershell
cd frontend
npm test            # single run
npm run test:watch
npm run build       # production build
```

| File | Covers |
|---|---|
| `src/test/layout.test.jsx` | Top navigation sections, notification badge, mobile "More" sheet, floating AI button visibility |
| `src/test/components.test.jsx` | Booking record list and form (no payments), image fallback, destination card links, route guards, login redirect to `/app`, error display |
| `src/test/maps.test.js` | Google Maps search/directions/route URL helpers |
| `src/test/utils.test.js` | Money/date formatting, distances, validation, itinerary reordering |
| `src/test/apiClient.test.js` | JWT header, error normalisation, network errors |

## Manual end-to-end checklist

1. `/actuator/health` is `UP`; `/api/states` returns 36 entries.
2. Landing → **States & UTs** → Telangana → suggested route opens Google Maps; a destination's "Get directions" opens Google Maps.
3. Explore: filter *Kerala + Backwaters + under ₹3,500/day + December*; switch to map view.
4. Sign in as `demo@travelmate.com` → dashboard (upcoming trips, itinerary timeline, budgets, AI panel, invitations).
5. *Goa Beach Escape* → Itinerary: add two overlapping activities (warning), then adjacent ones (no warning); drag between days.
6. Bookings → record a train with a PNR → mark Confirmed → add to itinerary → record as expense.
7. Expenses → add 100 USD → converted amount and "demo rate" note; Split → balances → record a settlement.
8. Group → invite `arjun@travelmate.com` as Viewer → log in as Arjun → accept → editing is blocked.
9. TravelMate AI → "Suggest five places to visit in Telangana" (offline planner or Gemini).
10. Admin → Bulk import `database/import-samples/destinations.sample.csv` with Dry run, then for real; edit a state.
