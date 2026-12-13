#!/usr/bin/env python3
"""
Build TravelMate's India catalogue from the curated source files.

Inputs  : database/seed/source/*.psv   (pipe-separated, hand-curated)
Outputs : database/seed/*.csv           (clean CSVs; same format the admin bulk importer accepts)
          backend/src/main/resources/db/migration/V2__india_catalogue.sql

Run from the project root:  python scripts/data/build_seed.py

Data rules (see docs/DATA_SOURCES.md):
  * Only real, well-known places. Coordinates are approximate (flagged in the data).
  * Opening hours, entry fees and official websites are left empty unless known with confidence.
  * Daily budgets are TravelMate estimates by tier and are always flagged as estimates.
  * Images are not hard-coded: the app loads the Wikipedia page image for `wikipedia_title`
    at runtime and shows a descriptive fallback when none is available.
"""
import csv, json, os, re, unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "database" / "seed" / "source"
OUT = ROOT / "database" / "seed"
SQL = ROOT / "backend" / "src" / "main" / "resources" / "db" / "migration" / "V2__india_catalogue.sql"

TIER_BUDGET = {"B": 2000, "M": 3500, "P": 6000}
TIER_NAME = {"B": "BUDGET", "M": "MID_RANGE", "P": "PREMIUM"}
SOURCE_NAME = "TravelMate curated dataset (general reference knowledge). Verify timings, fees and access before travel."

CATEGORY_TIPS = {
    "Hill Station": "Carry warm layers: evenings can be cold even in summer. Hill roads can close after heavy rain or snow, so check local advisories before driving.",
    "Beach": "Swim only at patrolled stretches and follow lifeguard flags; sea conditions change quickly during the monsoon.",
    "Heritage": "Hire a licensed guide at the entrance for context. Carry water and a hat for large open-air sites, and check the ASI or site website for current timings and tickets.",
    "Pilgrimage": "Dress modestly. Phones, cameras and footwear are often not allowed inside sanctums. Queues grow on festivals and weekends, so check the temple's official site for darshan timings.",
    "Spiritual": "Respect local customs and dress modestly at ashrams, monasteries and shrines. Ask before photographing people or rituals.",
    "Wildlife": "Safari permits are usually limited and sold on the official forest department portal; many parks close or restrict zones during the monsoon. Book ahead and verify dates.",
    "Nature": "Wear good walking shoes, carry water and avoid littering. Some trails and viewpoints close in heavy rain.",
    "City": "Use metro or app-based cabs to beat traffic, and start sightseeing early to avoid the midday heat.",
    "Adventure": "Book activities with registered operators and check safety gear. At altitude, acclimatise gradually and stay hydrated.",
    "Backwaters": "Confirm what is included in a houseboat package (meals, AC hours, route) before paying the operator.",
    "Desert": "Days are hot and nights cold in winter; carry sunscreen, sunglasses and a warm layer for dune camps.",
    "Island": "Ferry and permit rules apply to many islands. Book ferries early in peak season and carry cash, as ATMs can be limited.",
    "Lake": "Boating timings depend on weather and local rules; carry a light jacket for early mornings.",
    "Waterfall": "Falls are fullest in the monsoon but paths can be slippery and access may be restricted. Never swim in the plunge pool unless it is a designated area.",
    "Cultural": "Ask before photographing people, and buy crafts directly from artisans where possible.",
}
ILP_STATES = {"AR", "NL", "MZ", "MN"}
ILP_TIP = ("Indian visitors need an Inner Line Permit (ILP) for this state and foreign nationals need a Protected/"
           "Restricted Area Permit or registration. Apply through the state's official permit portal and check current rules before you travel.")
LAKSHADWEEP_TIP = ("All visitors need an entry permit from the Lakshadweep Administration, usually arranged with a tour package or "
                   "accommodation booking. Check current rules before you plan.")
PERMIT_TIP = "Permits are required for parts of this area. Check current permit rules with the state or district tourism office before you travel."
ALTITUDE_TIP = "This is a high-altitude area: rest on arrival, avoid alcohol for the first day and descend if you feel unwell."

# Activity categories used across TravelMate
CATS = ["SIGHTSEEING", "ADVENTURE", "NATURE", "BEACHES", "HERITAGE", "TEMPLES", "FOOD", "SHOPPING",
        "FAMILY", "WILDLIFE", "MUSEUMS", "CULTURAL", "RELAXATION"]
KEYWORDS = [
    ("MUSEUMS", ["museum", "gallery", "library", "science centre", "panorama and science", "muktangan", "indigenous cultures", "bharat bhavan", "anand bhavan", "hall of fame", "film city"]),
    ("FAMILY", ["railway", "toy train", "musical garden", "rock garden", "environmental park"]),
    ("WILDLIFE", ["national park", "sanctuary", "tiger reserve", "zoo", "zoological", "safari", "elephant camp", "bird"]),
    ("BEACHES", ["beach", "cove"]),
    ("TEMPLES", ["temple", "mandir", "math", "matha", "gurdwara", "gurudwara", "sahib", "dargah", "mosque", "masjid",
                 "church", "basilica", "cathedral", "monastery", "stupa", "vihara", "shrine", "jyotirlinga", "devi",
                 "ghat", "dham", "synagogue", "ashram", "pagoda", "satra", "kund", "theertham", "sarovar", "shikharji"]),
    ("SHOPPING", ["bazaar", "market", "keithel", "chowk", "causeway", "mg marg", "mall road", "haat", "plaza", "connaught"]),
    ("HERITAGE", ["fort", "palace", "mahal", "tomb", "caves", "cave temples", "ruins", "gateway", "minar", "darwaza",
                  "haveli", "stambha", "chariot", "rathas", "imambara", "residency", "jail", "pillar", "stepwell",
                  "vav", "observatory", "jantar mantar", "terminus", "chhatris", "bridge", "qila", "dzong",
                  "capitol", "rock shelters", "sinhagad", "pratapgad", "rabdentse", "lohagad", "rang ghar", "ghar", "rock carvings", "penance", "fontainhas", "white town",
                  "quarter", "jew town", "kala thoranam", "lighthouse", "vidhana soudha", "rashtrapati", "india gate"]),
    ("NATURE", ["falls", "waterfall", "lake", "garden", "park", "river", "dam", "reservoir", "island", "lagoon",
                "tso", "taal", "tal", "sagar", "forest", "grove", "bugyal", "meadow", "root bridge", "spice",
                "estate", "nets", "barrage", "mud volcano", "springs", "cave", "atoll", "bay", "satapada"]),
    ("ADVENTURE", ["trek", "peak", "pass", "dunes", "ropeway", "gondola", "take-off", "canyon", "tlang", "glacier",
                   "point", "top", "shikhar", "valley", "hill", "kibber", "langza", "triund", "chandrashila", "la"]),
]
DEST_CAT_DEFAULT = {"Beach": "BEACHES", "Heritage": "HERITAGE", "Pilgrimage": "TEMPLES", "Spiritual": "TEMPLES",
                    "Wildlife": "WILDLIFE", "Nature": "NATURE", "Waterfall": "NATURE", "Lake": "NATURE",
                    "Hill Station": "SIGHTSEEING", "City": "SIGHTSEEING", "Adventure": "ADVENTURE",
                    "Backwaters": "RELAXATION", "Desert": "ADVENTURE", "Island": "BEACHES", "Cultural": "CULTURAL"}
DURATION = {"MUSEUMS": 2, "WILDLIFE": 4, "BEACHES": 3, "TEMPLES": 1.5, "SHOPPING": 2, "HERITAGE": 2.5,
            "ADVENTURE": 4, "NATURE": 2.5, "SIGHTSEEING": 2, "CULTURAL": 2, "RELAXATION": 3, "FOOD": 2, "FAMILY": 3}

# Curated experiences: (destination, name, category, hours, indicative cost INR per person or null, description)
EXPERIENCES = [
    ("Alappuzha (Alleppey)", "Overnight houseboat cruise", "RELAXATION", 20, 9000, "Overnight cruise on a kettuvallam houseboat through the backwaters; price varies widely by boat, season and inclusions."),
    ("Alappuzha (Alleppey)", "Shikara canal ride", "NATURE", 2, 800, "Small-boat ride through narrow village canals that larger houseboats cannot enter."),
    ("Hyderabad", "Old City biryani and haleem food walk", "FOOD", 3, 1200, "Taste Hyderabadi biryani, kebabs and Irani chai around the Charminar area."),
    ("Hyderabad", "Golconda Fort sound and light show", "HERITAGE", 1.5, 250, "Evening show narrating the history of Golconda; check the language schedule locally."),
    ("Kochi", "Kathakali performance", "CULTURAL", 2, 500, "Watch the classical dance-drama of Kerala, often with a make-up demonstration beforehand."),
    ("Munnar", "Tea estate walk and factory visit", "NATURE", 3, 600, "Walk through tea gardens and see how leaves become tea."),
    ("Thekkady", "Periyar lake boat safari", "WILDLIFE", 1.5, 300, "Boat ride on Periyar Lake looking for elephants, gaur and birds; tickets are limited per departure."),
    ("Jaipur", "Hot-air balloon ride", "ADVENTURE", 3, 15000, "Sunrise balloon flight over forts and villages, weather permitting."),
    ("Jaipur", "Block-printing workshop", "CULTURAL", 3, 1500, "Hands-on workshop in traditional Rajasthani hand block printing."),
    ("Jaisalmer", "Camel safari and desert camp night", "ADVENTURE", 16, 3500, "Camel ride into the dunes with a night at a desert camp."),
    ("Udaipur", "Sunset boat ride on Lake Pichola", "RELAXATION", 1, 700, "Boat ride past the City Palace and Jag Mandir at sunset."),
    ("Rishikesh", "White-water rafting on the Ganga", "ADVENTURE", 3, 1500, "Rafting on graded rapids upstream of Rishikesh; usually suspended in the monsoon."),
    ("Rishikesh", "Ganga aarti at Triveni Ghat", "CULTURAL", 1, None, "Evening river ceremony with lamps, chants and bells."),
    ("Varanasi", "Sunrise boat ride on the Ganga", "CULTURAL", 2, 800, "Rowboat ride along the ghats at dawn."),
    ("Varanasi", "Ganga aarti at Dashashwamedh Ghat", "CULTURAL", 1.5, None, "The famous evening aarti, watched from the ghat steps or a boat."),
    ("Haridwar", "Ganga aarti at Har Ki Pauri", "CULTURAL", 1, None, "Evening aarti with floating diyas on the river."),
    ("Bir Billing", "Tandem paragliding flight", "ADVENTURE", 2, 3500, "Tandem flight with a certified pilot from Billing; flights depend on weather."),
    ("Manali", "Snow activities at Solang Valley", "ADVENTURE", 4, 2000, "Skiing, snow tubing and ropeway rides depending on the season."),
    ("Goa", "Spice plantation tour", "NATURE", 3, 900, "Guided tour of a spice farm with a traditional Goan lunch."),
    ("North Goa", "Saturday night market", "SHOPPING", 3, None, "Seasonal night markets with food, music and stalls; check dates for the current season."),
    ("Palolem Beach", "Kayaking along the bay", "BEACHES", 2, 600, "Paddle along the calm bay to Butterfly Beach."),
    ("Havelock Island (Swaraj Dweep)", "Introductory scuba dive", "ADVENTURE", 3, 6000, "Beginner shore or boat dive with a certified dive centre."),
    ("Ranthambore", "Jeep safari", "WILDLIFE", 3.5, 2000, "Morning or afternoon safari in an assigned zone; book on the official portal."),
    ("Jim Corbett National Park", "Jeep safari", "WILDLIFE", 3.5, 2500, "Safari into a Corbett zone; permits are booked on the official portal."),
    ("Kaziranga National Park", "Jeep safari", "WILDLIFE", 3, 2500, "Safari through grasslands to spot one-horned rhinos and wild buffalo."),
    ("Sundarbans", "Mangrove boat safari", "WILDLIFE", 6, 2500, "Boat journey through mangrove channels with watchtower stops."),
    ("Darjeeling", "Toy train joy ride", "FAMILY", 2, 1500, "Short heritage ride on the Darjeeling Himalayan Railway, usually via Batasia Loop."),
    ("Darjeeling", "Tiger Hill sunrise", "SIGHTSEEING", 3, 300, "Early-morning drive to watch sunrise over Kanchenjunga."),
    ("Ooty", "Nilgiri Mountain Railway ride", "FAMILY", 5, 600, "Rack railway journey through the Nilgiri hills."),
    ("Mumbai", "Street food trail", "FOOD", 3, 1000, "Vada pav, pav bhaji and more across classic Mumbai food spots."),
    ("Kolkata", "Sweets and street food walk", "FOOD", 3, 800, "Rosogolla, mishti doi, kathi rolls and phuchka."),
    ("Amritsar", "Langar at the Golden Temple", "CULTURAL", 1.5, None, "Share a meal at the community kitchen that serves thousands every day."),
    ("Amritsar", "Attari–Wagah Beating Retreat ceremony", "CULTURAL", 3, None, "Evening border ceremony; arrive early as seating fills fast."),
    ("Srinagar", "Shikara ride on Dal Lake", "RELAXATION", 2, 1000, "Shikara ride past houseboats and floating markets."),
    ("Leh", "Monastery circuit day trip", "CULTURAL", 7, 2500, "Visit Thiksey, Shey and Hemis monasteries in a day."),
    ("Spiti Valley", "Village homestay experience", "CULTURAL", 18, 1500, "Stay with a local family in a high-altitude village."),
    ("Hampi", "Coracle ride on the Tungabhadra", "NATURE", 1, 300, "Round-boat ride among the boulders when water levels allow."),
    ("Coorg", "Coffee plantation walk", "NATURE", 2, 500, "Guided walk through a coffee and pepper estate."),
    ("Mysuru", "Mysore Palace illumination", "HERITAGE", 1, None, "The palace is lit up on select evenings; check the current schedule."),
    ("Puducherry", "Heritage walk in White Town", "HERITAGE", 2, None, "Self-guided walk through the French quarter's streets and villas."),
    ("Chilika Lake", "Dolphin-spotting boat trip", "WILDLIFE", 3, 1500, "Boat trip from Satapada to look for Irrawaddy dolphins."),
    ("Rann of Kutch", "Full-moon walk on the White Rann", "NATURE", 2, None, "Walk on the salt flats under moonlight during the Rann season."),
    ("Gir National Park", "Lion safari", "WILDLIFE", 3, 2500, "Gypsy safari in Gir; permits are limited and booked online."),
    ("Shillong", "Living root bridge day trip", "NATURE", 8, 2500, "Day trip to the root bridges and waterfalls of the Khasi Hills."),
    ("Dawki", "Boating on the Umngot river", "NATURE", 1, 1000, "Boat ride on famously clear water."),
    ("Gulmarg", "Gondola ride", "ADVENTURE", 3, 1500, "Cable car ride towards Apharwat; phase 2 depends on weather."),
    ("Agra", "Taj Mahal at sunrise", "HERITAGE", 3, None, "Visit early for softer light and smaller crowds; the Taj is closed on Fridays."),
]

def slugify(s):
    s = unicodedata.normalize("NFKD", s).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", "-", s.lower()).strip("-")

def q(v):
    if v is None or v == "":
        return "NULL"
    if isinstance(v, bool):
        return "TRUE" if v else "FALSE"
    if isinstance(v, (int, float)):
        return str(v)
    return "'" + str(v).replace("'", "''") + "'"

def read_psv(name):
    with open(SRC / name, encoding="utf-8") as f:
        rows = [l.rstrip("\n") for l in f if l.strip()]
    header = rows[0].split("|")
    out = []
    for i, line in enumerate(rows[1:], start=2):
        parts = line.split("|")
        if len(parts) != len(header):
            raise SystemExit(f"{name}:{i}: expected {len(header)} fields, got {len(parts)}")
        out.append(dict(zip(header, [p.strip() for p in parts])))
    return out

def infer_category(name, dest_cat):
    n = " " + name.lower() + " "
    for cat, words in KEYWORDS:
        for w in words:
            if w == "la":
                if re.search(r"\bla\b", n):
                    return cat
            elif w in n:
                return cat
    return DEST_CAT_DEFAULT.get(dest_cat, "SIGHTSEEING")

def main():
    states = read_psv("states.psv")
    dests = read_psv("destinations.psv")
    hotels = read_psv("hotels.psv")
    providers = read_psv("transport_providers.psv")
    codes = {s["code"] for s in states}
    assert len(states) == 36 and len(codes) == 36, "need 28 states + 8 UTs"
    assert sum(s["type"] == "STATE" for s in states) == 28
    assert sum(s["type"] == "UNION_TERRITORY" for s in states) == 8

    slugs, names = set(), {}
    for d in dests:
        if d["state"] not in codes:
            raise SystemExit(f"unknown state {d['state']} for {d['name']}")
        lat, lng = float(d["latitude"]), float(d["longitude"])
        if not (6 <= lat <= 37.5 and 68 <= lng <= 97.5):
            raise SystemExit(f"coordinates outside India for {d['name']}: {lat},{lng}")
        slug = slugify(d["name"])
        if slug in slugs:
            slug = f"{slug}-{d['state'].lower()}"
        slugs.add(slug)
        d["slug"] = slug
        if d["name"] in names:
            raise SystemExit(f"duplicate destination name {d['name']}")
        names[d["name"]] = d
    per_state = {c: 0 for c in codes}
    for d in dests:
        per_state[d["state"]] += 1
    thin = [c for c, n in per_state.items() if n < 3]
    if thin:
        raise SystemExit(f"states with fewer than 3 destinations: {thin}")

    sql = ["-- =====================================================================",
           "-- TravelMate India Edition - V2 catalogue seed.",
           "-- GENERATED by scripts/data/build_seed.py from database/seed/source/*.psv",
           "-- Do not edit by hand: edit the source files and re-run the generator.",
           f"-- {len(states)} states/UTs, {len(dests)} destinations.",
           "-- Coordinates are approximate. Budgets are TravelMate estimates.",
           "-- Opening hours / entry fees are intentionally left empty (verify locally).",
           "-- =====================================================================", ""]

    # states
    sql.append("INSERT INTO states (code, slug, name, region_type, capital, zone, latitude, longitude, description, official_tourism_website, wikipedia_title) VALUES")
    sql.append(",\n".join(
        f"  ({q(s['code'])}, {q(s['slug'])}, {q(s['name'])}, {q(s['type'])}, {q(s['capital'])}, {q(s['region'])}, "
        f"{s['latitude']}, {s['longitude']}, {q(s['description'])}, {q(s['official_tourism_website'])}, {q(s['name'])})"
        for s in states) + ";\n")

    # districts
    districts = sorted({(d["state"], d["district"]) for d in dests})
    sql.append("INSERT INTO districts (state_id, name, slug)")
    sql.append("SELECT s.id, v.name, v.slug FROM states s JOIN (VALUES")
    sql.append(",\n".join(f"  ({q(c)}, {q(n)}, {q(slugify(n))})" for c, n in districts))
    sql.append(") AS v(code, name, slug) ON s.code = v.code;\n")

    # destinations
    dest_rows, attraction_rows, activity_rows = [], [], []
    csv_dest, csv_attr = [], []
    for d in dests:
        tags = [t.strip() for t in d["tags"].split(",") if t.strip()]
        tips = [CATEGORY_TIPS[d["category"]]]
        if d["state"] in ILP_STATES:
            tips.append(ILP_TIP)
        elif d["state"] == "LD":
            tips.append(LAKSHADWEEP_TIP)
        elif "permit" in tags or "permit" in d["description"].lower():
            tips.append(PERMIT_TIP)
        if "high altitude" in tags or d["state"] == "LA" or d["name"] in ("Spiti Valley", "Tsomgo Lake", "Tawang", "Kedarnath", "Badrinath"):
            tips.append(ALTITUDE_TIP)
        wiki = d["wikipedia_title"] or d["name"]
        budget = TIER_BUDGET[d["tier"]]
        featured = int(d["popularity"]) >= 90
        source_url = "https://en.wikipedia.org/wiki/" + wiki.replace(" ", "_")
        dest_rows.append(
            f"  ({q(d['name'])}, {q(d['slug'])}, {q(d['state'])}, {q(d['district'])}, {q(d['nearest_town'])}, "
            f"{q(d['category'])}, {q(d['description'])}, {d['latitude']}, {d['longitude']}, {q(wiki)}, "
            f"{q(d['best_season'])}, {int(d['days'])}, {budget}, {q(TIER_NAME[d['tier']])}, {int(d['popularity'])}, "
            f"{q(','.join(tags))}, {q(' '.join(tips))}, {q(SOURCE_NAME)}, {q(source_url)}, {q(featured)})")
        attractions = [a.strip() for a in d["attractions"].split(";") if a.strip()]
        for i, a in enumerate(attractions):
            cat = infer_category(a, d["category"])
            attraction_rows.append(f"  ({q(d['slug'])}, {q(a)}, {q(cat)}, {i})")
            activity_rows.append(
                f"  ({q(d['slug'])}, {q(a)}, {q('Visit ' + a)}, {q(cat)}, "
                f"{q('Explore ' + a + ' in ' + d['name'] + '. Check current timings and tickets locally before you go.')}, "
                f"{DURATION.get(cat, 2)}, NULL, {q(d['best_season'])}, {q(','.join(tags[:3]))})")
            csv_attr.append({"destination_slug": d["slug"], "name": a, "category": cat})
        csv_dest.append({
            "name": d["name"], "state_code": d["state"], "district": d["district"], "nearest_town": d["nearest_town"],
            "category": d["category"], "latitude": d["latitude"], "longitude": d["longitude"],
            "best_season": d["best_season"], "recommended_duration_days": d["days"],
            "estimated_daily_budget": budget, "popularity": d["popularity"], "tags": ";".join(tags),
            "attractions": ";".join(attractions), "wikipedia_title": wiki, "description": d["description"],
            "official_website": "", "opening_hours": "", "entry_fee": "", "main_image_url": "",
            "source_name": SOURCE_NAME, "source_url": source_url})

    sql.append("INSERT INTO destinations (name, slug, state_id, district_id, nearest_town, category, description, latitude, longitude, "
               "coordinates_approximate, wikipedia_title, image_credit, best_season, recommended_duration_days, estimated_daily_budget, "
               "currency, budget_is_estimate, budget_tier, popularity, tags, travel_tips, source_name, source_url, featured)")
    sql.append("SELECT v.name, v.slug, s.id, d.id, v.nearest_town, v.category, v.description, v.lat, v.lng, TRUE, v.wiki, "
               "'Wikipedia / Wikimedia Commons (loaded at runtime)', v.season, v.days, v.budget, 'INR', TRUE, v.tier, v.popularity, "
               "v.tags, v.tips, v.source_name, v.source_url, v.featured")
    sql.append("FROM (VALUES")
    sql.append(",\n".join(dest_rows))
    sql.append(") AS v(name, slug, code, district, nearest_town, category, description, lat, lng, wiki, season, days, budget, tier, "
               "popularity, tags, tips, source_name, source_url, featured)")
    sql.append("JOIN states s ON s.code = v.code LEFT JOIN districts d ON d.state_id = s.id AND d.name = v.district;\n")

    sql.append("INSERT INTO attractions (destination_id, name, category, source_name, sort_order)")
    sql.append("SELECT d.id, v.name, v.category, 'TravelMate curated dataset', v.sort_order FROM (VALUES")
    sql.append(",\n".join(attraction_rows))
    sql.append(") AS v(slug, name, category, sort_order) JOIN destinations d ON d.slug = v.slug;\n")

    sql.append("INSERT INTO activities (destination_id, attraction_id, name, category, description, duration_hours, estimated_cost, "
               "currency, cost_is_estimate, best_time, tags)")
    sql.append("SELECT d.id, a.id, v.name, v.category, v.description, v.hours, CAST(v.cost AS NUMERIC(14, 2)), 'INR', TRUE, v.best_time, v.tags FROM (VALUES")
    sql.append(",\n".join(activity_rows))
    sql.append(") AS v(slug, attraction, name, category, description, hours, cost, best_time, tags)")
    sql.append("JOIN destinations d ON d.slug = v.slug LEFT JOIN attractions a ON a.destination_id = d.id AND a.name = v.attraction;\n")

    exp_rows = []
    for dest_name, name, cat, hours, cost, desc in EXPERIENCES:
        if dest_name == "Goa":
            dest_name = "North Goa"
        if dest_name not in names:
            raise SystemExit(f"experience for unknown destination {dest_name}")
        assert cat in CATS
        exp_rows.append(f"  ({q(names[dest_name]['slug'])}, {q(name)}, {q(cat)}, {q(desc)}, {hours}, {q(cost)})")
    sql.append("INSERT INTO activities (destination_id, name, category, description, duration_hours, estimated_cost, currency, cost_is_estimate)")
    sql.append("SELECT d.id, v.name, v.category, v.description, v.hours, CAST(v.cost AS NUMERIC(14, 2)), 'INR', TRUE FROM (VALUES")
    sql.append(",\n".join(exp_rows))
    sql.append(") AS v(slug, name, category, description, hours, cost) JOIN destinations d ON d.slug = v.slug;\n")

    hotel_rows, csv_hotels = [], []
    for h in hotels:
        if h["destination"] not in names:
            raise SystemExit(f"hotel {h['name']} references unknown destination {h['destination']}")
        hotel_rows.append(f"  ({q(names[h['destination']]['slug'])}, {q(h['name'])}, {q(h['property_type'])}, {q(h['price_tier'])}, "
                          f"{q(h['area'])}, {h['latitude']}, {h['longitude']})")
        csv_hotels.append({"destination_slug": names[h["destination"]]["slug"], **{k: v for k, v in h.items() if k != "destination"}})
    sql.append("INSERT INTO hotels (destination_id, name, property_type, price_tier, area, latitude, longitude, currency, source_name, description)")
    sql.append("SELECT d.id, v.name, v.ptype, v.tier, v.area, v.lat, v.lng, 'INR', 'TravelMate curated list of well-known properties', "
               "'Well-known property listed for planning. TravelMate does not take reservations: check rates, availability and amenities with the property or a booking site.' FROM (VALUES")
    sql.append(",\n".join(hotel_rows))
    sql.append(") AS v(slug, name, ptype, tier, area, lat, lng) JOIN destinations d ON d.slug = v.slug;\n")

    sql.append("INSERT INTO transport_options (name, transport_type, coverage, website, notes) VALUES")
    sql.append(",\n".join(f"  ({q(p['name'])}, {q(p['transport_type'])}, {q(p['coverage'])}, {q(p['website'])}, {q(p['notes'])})"
                          for p in providers) + ";\n")

    SQL.write_text("\n".join(sql), encoding="utf-8")

    def write_csv(name, rows):
        with open(OUT / name, "w", newline="", encoding="utf-8") as f:
            w = csv.DictWriter(f, fieldnames=list(rows[0].keys()))
            w.writeheader()
            w.writerows(rows)
    write_csv("states.csv", [{"code": s["code"], "slug": s["slug"], "name": s["name"], "region_type": s["type"],
                              "capital": s["capital"], "zone": s["region"], "latitude": s["latitude"],
                              "longitude": s["longitude"], "official_tourism_website": s["official_tourism_website"],
                              "description": s["description"]} for s in states])
    write_csv("destinations.csv", csv_dest)
    write_csv("attractions.csv", csv_attr)
    write_csv("hotels.csv", csv_hotels)
    write_csv("transport_providers.csv", providers)

    samples = ROOT / "database" / "import-samples"
    samples.mkdir(exist_ok=True)
    print(f"states={len(states)} destinations={len(dests)} districts={len(districts)} attractions={len(attraction_rows)} "
          f"activities={len(activity_rows) + len(exp_rows)} hotels={len(hotel_rows)} providers={len(providers)}")
    print("min per state:", min(per_state.values()), "max:", max(per_state.values()))

if __name__ == "__main__":
    main()
