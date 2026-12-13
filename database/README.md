# TravelMate database (PostgreSQL)

TravelMate uses **PostgreSQL 14 or newer** (16/17 recommended). The schema and all seed data are managed by
**Flyway** migrations that run automatically when the backend starts - you never run the table scripts by hand.

| Path | Purpose |
|---|---|
| `create_database.sql` | One-time local setup: creates the `travelmate` role and database |
| `reset_database.sql` | Drops and recreates the local database (all data lost) |
| `seed/source/*.psv` | The curated source data (pipe-separated, human-editable) |
| `seed/*.csv` | Same data in the import format (generated) |
| `import-samples/` | Small CSV/JSON examples for Admin > Import |
| `../backend/src/main/resources/db/migration/` | Flyway migrations `V1` (schema), `V2` (India catalogue, generated), `V3` (currencies, demo rates, demo users) |

## Local setup (Windows)

```powershell
# 1. Install PostgreSQL (includes psql and pgAdmin)
winget install PostgreSQL.PostgreSQL.17
# 2. Open a NEW PowerShell window so psql is on PATH (or use "C:\Program Files\PostgreSQL\17\bin\psql.exe")
psql -U postgres -f database\create_database.sql
```

Then start the backend - Flyway creates 30 tables and loads the catalogue on first start.

## What is in the seed data

| Data | Rows |
|---|---|
| States / union territories | 36 (28 + 8) |
| Districts referenced | 191 |
| Destinations | 253 (at least 3 per state/UT; Telangana 12, Kerala 10) |
| Attractions | 822 |
| Activities | 869 (one "Visit ..." per attraction + curated experiences) |
| Hotels / stays | 42 well-known properties (price *tier* only, no prices or availability) |
| Transport providers | 11 external booking/planning websites |
| Currencies | 11, with clearly labelled **demo** exchange rates |
| Users | 5 demo accounts (see main README) |

This is a **curated starter catalogue, not a complete list of every tourist place in India**. Every destination is
a real place; coordinates are approximate (marked `coordinates_approximate = true`), daily budgets are TravelMate
estimates (`budget_is_estimate = true`), and opening hours, entry fees and official websites are left empty unless
known. Each record carries `source_name` and a `source_url` (usually the Wikipedia article) so it can be checked.

## Regenerating the catalogue migration

Edit the `.psv` files and run:

```powershell
python scripts\data\build_seed.py
```

The script validates the data (36 regions, coordinates inside India, minimum 3 places per region) and rewrites
`V2__india_catalogue.sql` and `seed/*.csv`. **Only do this before a database has been created**, because Flyway
refuses to start when an applied migration changes. For a running database, add data through **Admin > Import**
(or add a new migration such as `V4__more_places.sql`).

## Bulk import (Admin > Import)

Upload CSV (header row) or JSON (array of objects) for `destinations`, `attractions` or `hotels`. Rows are
*upserted* (destinations by state + name; attractions and hotels by destination + name), invalid rows are reported
with their row number, and **Dry run** validates without saving. Limits: 5 MB, 5000 rows per file.

Key columns - see `import-samples/` and `seed/*.csv` for full examples:

* **destinations**: `name`*, `state_code`* (e.g. `TG`) or `state`, `category`*, `latitude`*, `longitude`*, `district`,
  `nearest_town`, `best_season`, `recommended_duration_days`, `estimated_daily_budget`, `popularity`, `tags` (`;`),
  `attractions` (`;`), `wikipedia_title`, `description`, `official_website`, `opening_hours`, `entry_fee`,
  `main_image_url`, `source_name`, `source_url`, `coordinates_approximate`
* **attractions**: `destination_slug`* (or `destination`), `name`*, `category` (SIGHTSEEING, HERITAGE, TEMPLES, NATURE ...),
  `description`, `latitude`, `longitude`, `opening_hours`, `entry_fee`, `official_website`, `source_name`, `source_url`
* **hotels**: `destination_slug`*, `name`*, `property_type` (HOTEL, RESORT, HOSTEL, HOMESTAY, GUEST_HOUSE, HERITAGE),
  `price_tier` (BUDGET, MID_RANGE, PREMIUM, LUXURY), `area`, `address`, `latitude`, `longitude`, `amenities` (`;`), `website`, `description`

The sample rows are real places but are marked "verify before publishing" - check every fact against an
authoritative source before importing into a public deployment. Import `destinations.sample.csv` before
`attractions.sample.json` (the attraction refers to the imported `nagarjuna-sagar` destination).

## Backups

```powershell
pg_dump -U travelmate -d travelmate -F c -f travelmate.backup
pg_restore -U travelmate -d travelmate --clean travelmate.backup
```
