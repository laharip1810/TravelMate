# TravelMate REST API

Base URL: `http://localhost:8080` locally, or your Render API URL. Interactive docs (Swagger UI): `/swagger-ui.html`; OpenAPI JSON: `/v3/api-docs`. A Postman collection is in `postman/`.

**Authentication** - `POST /api/auth/login` returns `{ token, user }`. Send `Authorization: Bearer <token>` on every other call. Tokens expire after `JWT_EXPIRATION_MINUTES` (default 24 h); logout revokes the token.

**Access** - "Public" = no token needed (GET only). "User" = any signed-in user; trip endpoints additionally check trip membership: OWNER (everything), MEMBER (edit itinerary, expenses, comments, bookings), VIEWER (read only). Non-members get 404 so trip ids are not leaked. "Admin" = ROLE_ADMIN.

**Errors** - JSON `{ status, error, code, message, path, timestamp, fieldErrors? }`. 400 validation, 401 no/invalid token, 403 role/permission, 404 not found, 409 conflict (e.g. duplicate email), 429 AI rate limit, 503 Gemini unavailable (the assistant falls back to its offline planner instead of failing).

**Money** - amounts are decimals (BigDecimal) with an ISO currency code. Estimates are flagged (`budgetIsEstimate`, `costIsEstimate`); exchange rates carry `source` = DEMO | MANUAL | IDENTITY and are never presented as live.

Health check: `GET /actuator/health` -> `{"status":"UP"}`.

## Activity

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/activities` | Public | Search activities (q, destinationId, state, category, maxCost, sort, page, size) |
| GET | `/api/activities/recommendations` | Public | Personalised recommendations (tripId or destinationId, interests, travelStyle, maxBudget, availableHours, maxDistanceKm, limit) |
| GET | `/api/activities/{id}` | Public |  |

## Admin Admin

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/admin/dashboard` | Admin |  |
| GET | `/api/admin/analytics` | Admin |  |
| GET | `/api/admin/users` | Admin |  |
| PATCH | `/api/admin/users/{id}/roles` | Admin |  |
| PATCH | `/api/admin/users/{id}/status` | Admin |  |
| GET | `/api/admin/rates` | Admin |  |
| PUT | `/api/admin/rates` | Admin | Set a manual exchange rate (per USD) |
| GET | `/api/admin/reviews` | Admin |  |
| PATCH | `/api/admin/reviews/{id}` | Admin |  |
| DELETE | `/api/admin/reviews/{id}` | Admin |  |

## Admin AdminCatalog

| Method | Path | Access | Notes |
|---|---|---|---|
| PUT | `/api/admin/states/{id}` | Admin | Edit a state/UT description, capital, website, image |
| POST | `/api/admin/destinations` | Admin |  |
| PUT | `/api/admin/destinations/{id}` | Admin |  |
| DELETE | `/api/admin/destinations/{id}` | Admin |  |
| POST | `/api/admin/attractions` | Admin |  |
| PUT | `/api/admin/attractions/{id}` | Admin |  |
| DELETE | `/api/admin/attractions/{id}` | Admin |  |
| POST | `/api/admin/activities` | Admin |  |
| PUT | `/api/admin/activities/{id}` | Admin |  |
| DELETE | `/api/admin/activities/{id}` | Admin |  |
| POST | `/api/admin/hotels` | Admin |  |
| PUT | `/api/admin/hotels/{id}` | Admin |  |
| DELETE | `/api/admin/hotels/{id}` | Admin |  |
| POST | `/api/admin/transport` | Admin |  |
| PUT | `/api/admin/transport/{id}` | Admin |  |
| DELETE | `/api/admin/transport/{id}` | Admin |  |
| POST | `/api/admin/import/{entity}` | Admin | Bulk import destinations|attractions|hotels (CSV/JSON, dryRun) |

## Assistant

| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/api/assistant/chat` | User | Ask TravelMate AI (message, conversationId?, tripId?) |
| GET | `/api/assistant/conversations` | User |  |
| GET | `/api/assistant/conversations/{id}` | User |  |
| DELETE | `/api/assistant/conversations/{id}` | User |  |
| GET | `/api/assistant/suggestions` | User | Suggested questions + whether Gemini is configured |

## Auth

| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/api/auth/register` | Public | Create an account, returns JWT + user |
| POST | `/api/auth/login` | Public | Log in, returns JWT + user |
| POST | `/api/auth/logout` | User | Revoke the current token |

## Avatar

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/users/{id}/avatar` | Public | Profile photo bytes (public) |

## Booking

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/bookings` | User | My booking records (status, type filters) |
| GET | `/api/trips/{tripId}/bookings` | User |  |
| GET | `/api/bookings/{id}` | User |  |
| POST | `/api/bookings` | User | Record a booking made with an external provider |
| PUT | `/api/bookings/{id}` | User |  |
| PATCH | `/api/bookings/{id}/status` | User | PLANNED / CONFIRMED / CANCELLED / COMPLETED |
| POST | `/api/bookings/{id}/itinerary` | User | Add the booking to the trip itinerary |
| POST | `/api/bookings/{id}/expense` | User | Record the booking amount as a trip expense |
| DELETE | `/api/bookings/{id}` | User |  |

## Destination

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/states` | Public | All 36 states / UTs (type=STATE|UNION_TERRITORY) |
| GET | `/api/states/{idOrSlug}` | Public | State page: districts, destinations, categories, suggested route |
| GET | `/api/states/{idOrSlug}/districts` | Public |  |
| GET | `/api/destinations` | Public | Search: q, state (slug/code), districtId, category, minBudget, maxBudget, month (1-12), maxDays, travelStyle, sort (popularity|budget|name), direction, page, size |
| GET | `/api/destinations/featured` | Public |  |
| GET | `/api/destinations/collections` | Public |  |
| GET | `/api/destinations/categories` | Public |  |
| GET | `/api/destinations/recommendations` | Public |  |
| GET | `/api/destinations/{idOrSlug}` | Public | Destination guide: attractions, nearby, tips, sources, map links |
| GET | `/api/destinations/{id}/attractions` | Public |  |
| GET | `/api/destinations/{id}/nearby` | Public | Nearest destinations by straight-line distance |
| GET | `/api/destinations/{id}/hotels` | Public |  |

## Expense

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/trips/{tripId}/expenses` | User |  |
| POST | `/api/trips/{tripId}/expenses` | User |  |
| PUT | `/api/expenses/{id}` | User |  |
| DELETE | `/api/expenses/{id}` | User |  |
| GET | `/api/trips/{tripId}/budget-summary` | User |  |
| PUT | `/api/trips/{tripId}/budget-allocations` | User |  |
| GET | `/api/trips/{tripId}/balances` | User | Who owes whom (simplified debts) |
| GET | `/api/trips/{tripId}/settlements` | User |  |
| POST | `/api/trips/{tripId}/settlements` | User |  |
| DELETE | `/api/trips/{tripId}/settlements/{settlementId}` | User |  |

## Favourite

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/favourites` | User |  |
| POST | `/api/favourites` | User |  |
| DELETE | `/api/favourites/{targetType}/{targetId}` | User |  |

## Group

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/trips/{tripId}/members` | User |  |
| PATCH | `/api/trips/{tripId}/members/{memberId}` | User |  |
| DELETE | `/api/trips/{tripId}/members/{memberId}` | User |  |
| GET | `/api/trips/{tripId}/invitations` | User |  |
| POST | `/api/trips/{tripId}/invitations` | User |  |
| DELETE | `/api/trips/{tripId}/invitations/{invitationId}` | User |  |
| GET | `/api/invitations` | User |  |
| POST | `/api/invitations/{id}/accept` | User |  |
| POST | `/api/invitations/{id}/reject` | User |  |
| GET | `/api/trips/{tripId}/comments` | User |  |
| POST | `/api/trips/{tripId}/comments` | User |  |
| DELETE | `/api/trips/{tripId}/comments/{commentId}` | User |  |

## Hotel

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/hotels` | Public |  |
| GET | `/api/hotels/{id}` | Public |  |
| POST | `/api/hotels` | User |  |
| PUT | `/api/hotels/{id}` | User |  |
| DELETE | `/api/hotels/{id}` | User |  |

## Itinerary

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/trips/{tripId}/itinerary` | User |  |
| POST | `/api/trips/{tripId}/itinerary` | User |  |
| PUT | `/api/trips/{tripId}/itinerary/reorder` | User | Reorder / move items between days |
| PUT | `/api/itinerary/{id}` | User |  |
| PATCH | `/api/itinerary/{id}/complete` | User |  |
| DELETE | `/api/itinerary/{id}` | User |  |

## Misc

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/dashboard` | User |  |
| GET | `/api/currencies` | Public |  |
| GET | `/api/currencies/rates` | Public |  |
| GET | `/api/currencies/convert` | Public |  |
| GET | `/api/maps/distance` | Public |  |
| GET | `/api/maps/points` | Public | Map markers (destinationId, state, tripId) |
| GET | `/api/trips/{tripId}/map/route` | User | Google Maps directions URL through the trip stops |
| GET | `/api/config/public` | Public | Public config: Gemini configured?, tiles, counts, data notice |

## Notification

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/notifications` | User |  |
| GET | `/api/notifications/unread-count` | User |  |
| PATCH | `/api/notifications/{id}/read` | User |  |
| POST | `/api/notifications/read-all` | User |  |
| DELETE | `/api/notifications/{id}` | User |  |

## Review

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/reviews` | Public |  |
| GET | `/api/reviews/mine` | User |  |
| POST | `/api/reviews` | User |  |
| PUT | `/api/reviews/{id}` | User |  |
| DELETE | `/api/reviews/{id}` | User |  |

## Transport

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/transport/providers` | Public |  |
| GET | `/api/transport/plan` | Public | Provider links for a from/to route (optional coordinates); no live availability or fares |

## Trip

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/trips` | User |  |
| POST | `/api/trips` | User |  |
| GET | `/api/trips/{id}` | User |  |
| PUT | `/api/trips/{id}` | User |  |
| PATCH | `/api/trips/{id}/status` | User |  |
| PATCH | `/api/trips/{id}/archive` | User |  |
| POST | `/api/trips/{id}/duplicate` | User | Copy a trip with its itinerary |
| DELETE | `/api/trips/{id}` | User |  |
| GET | `/api/trips/{id}/map` | User |  |

## User

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/users/me` | User |  |
| PUT | `/api/users/me` | User |  |
| PUT | `/api/users/me/password` | User |  |
| POST | `/api/users/me/avatar` | User |  |
| DELETE | `/api/users/me/avatar` | User |  |
| GET | `/api/users/me/history` | User |  |
