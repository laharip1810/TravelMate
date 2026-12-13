# Destination data: sources, quality rules and bulk import

## What ships with TravelMate

A curated **starter catalogue** of real places, generated from human-editable files in `database/seed/source/`:

* **36 regions** - all 28 states and 8 union territories, each with at least 3 destinations
  (e.g. Telangana 12, Karnataka 12, Tamil Nadu 11, Kerala 10, Rajasthan 10, Andhra Pradesh 10).
* **253 destinations** across cities, hill stations, beaches, waterfalls, lakes, national parks and sanctuaries,
  forts and palaces, temples and pilgrimage towns, heritage sites, adventure and offbeat places.
* **822 attractions** (things to see inside each destination) and **869 activities**.
* **42 well-known stays** (palaces, resorts, hostels) with a price *tier* only, and **11 transport providers**.

**It does not contain every tourist place in India**, and the app never claims it does. It is designed to grow through
Admin > Import or new migrations.

## Quality rules applied

| Rule | How it is applied |
|---|---|
| No fake places | Every destination, attraction and stay is a real, publicly documented place. |
| No invented hours or fees | `opening_hours` and `entry_fee` are empty in the seed data; the UI says "check locally / on the official site". Admins may fill them only from verified sources. |
| Estimated vs verified prices | Daily budgets come from three tiers (≈ ₹2,000 / ₹3,500 / ₹6,000 per person per day) and are stored with `budget_is_estimate = true`; activity costs are either empty or flagged `cost_is_estimate`; stays show a tier and the typical range for that tier, never a quote. |
| No fabricated websites | State tourism websites are filled only for boards whose official domain is well established (Gujarat, Himachal Pradesh, Karnataka, Kerala, Madhya Pradesh, Maharashtra, Odisha, Rajasthan, Tamil Nadu, Uttarakhand, West Bengal); all destination `official_website` fields are empty until verified. Provider links point to the providers' main domains. |
| Matching images | No stock photos. The browser loads the lead image of the place's own Wikipedia article (`wikipedia_title`) from Wikimedia Commons and credits it; if there is none, a labelled illustration for the category is shown. Admins can set `main_image_url` with an `image_credit`. |
| Sources | Every destination and attraction has `source_name` and a `source_url` (the Wikipedia article) shown on the destination page. |
| Approximate coordinates | Marked `coordinates_approximate = true`; navigation uses Google Maps by name, which is more reliable than a centroid. |

Treat the seed text as a convenient starting point: verify anything safety-relevant (permits, access, seasons) with
official sources before travel. Several remote destinations (e.g. in Ladakh, Sikkim, Arunachal Pradesh, Lakshadweep,
Andaman and Nicobar) carry a permit reminder in their travel tips.

## Demo data vs live information

| Live (fetched at the time you use it) | Static (stored in TravelMate) |
|---|---|
| Wikipedia photos, OpenStreetMap tiles, Google Maps directions (opened in Google Maps), Gemini answers | Destinations, attractions, activities, stays, budgets, exchange rates, transport provider list |

TravelMate never shows live availability, fares, PNR status, hotel prices or weather.

## Adding data

### Option 1 - Admin > Bulk import (running system)

1. Sign in as admin → **Admin console → Bulk import**.
2. Choose the entity (destinations, attractions, stays) and a `.csv` (header row) or `.json` (array of objects) file.
3. Tick **Dry run** first: every row is validated and errors are listed with row numbers; nothing is saved.
4. Untick and import. Rows are upserted - destinations by (state, name), attractions and stays by (destination, name) -
   so re-importing a corrected file updates instead of duplicating.

Limits: 5 MB and 5000 rows per file. Column reference and examples: [database/README.md](../database/README.md),
`database/import-samples/`, and the full seed in `database/seed/*.csv` (which is itself import-compatible).

Via API: `POST /api/admin/import/{destinations|attractions|hotels}?dryRun=true` with multipart field `file`, or the raw
CSV/JSON as the body (`Content-Type: text/csv` or `application/json`).

### Option 2 - Admin forms

*Admin → States & UTs / Destinations / Attractions / Activities / Stays / Transport* to add or edit single records.
States and UTs are fixed (36); their descriptions, capitals, websites and images are editable.

### Option 3 - Source files + migration (before first deployment, or as a new migration)

1. Edit `database/seed/source/*.psv` (pipe-separated: one destination per line; attractions separated by `;`).
2. `python scripts\data\build_seed.py` - validates (36 regions, coordinates within India's bounds, ≥3 per region,
   no duplicate names) and regenerates `V2__india_catalogue.sql` and `database/seed/*.csv`.
3. If a database already applied V2, don't overwrite it: import the CSVs through Admin > Import instead, or write a
   new `V4__...sql` migration.

## Suggested authoritative sources for verification

* State tourism boards and the Ministry of Tourism, Government of India (Incredible India).
* Archaeological Survey of India for protected monuments (timings and fees).
* Temple trust / national park / forest department websites for darshan timings, safari permits and closures.
* Wikipedia/Wikidata for coordinates and general descriptions (cite the article in `source_url`).
