# TravelMate AI - Google Gemini setup

TravelMate AI is the only AI integration. The browser talks to **TravelMate's backend** (`POST /api/assistant/chat`);
the backend calls Gemini's `generateContent` REST endpoint with the key in an `x-goog-api-key` header. **The key is
never sent to, stored in, or built into the frontend.**

## 1. Get a key

1. Go to **Google AI Studio**: https://aistudio.google.com/app/apikey and sign in with a Google account.
2. **Create API key** (in a new or existing Google Cloud project) and copy it.
3. Check the free-tier limits and pricing for your region in AI Studio; limits change over time and depend on the model.

## 2. Configure it

**Locally** - in the project-root `.env`:

```ini
GEMINI_API_KEY=your-key-here
GEMINI_MODEL=gemini-3.8-flash
AI_RATE_LIMIT_PER_MINUTE=10
```

Restart the backend. **On Render** - API service > *Environment* > add `GEMINI_API_KEY` (secret) > *Save changes*
(the service redeploys).

| Variable | Default | Meaning |
|---|---|---|
| `GEMINI_API_KEY` | empty | Empty = offline planner only |
| `GEMINI_MODEL` | `gemini-3.8-flash` | Any text model your key can use. Google retires models over time - if calls fail with 404, pick a current model from https://ai.google.dev/gemini-api/docs/models |
| `GEMINI_TIMEOUT_SECONDS` | `30` | Request timeout |
| `AI_RATE_LIMIT_PER_MINUTE` | `10` | Per-user limit enforced by TravelMate (HTTP 429 when exceeded) |
| `GEMINI_BASE_URL` | `https://generativelanguage.googleapis.com/v1beta` | Override only for testing |

## 3. Verify

* `GET /api/config/public` -> `"geminiConfigured": true`
* Web app > **TravelMate AI**: the side panel shows *Gemini connected* instead of *Gemini not configured*; Settings shows the same.
* Ask "Plan a four-day trip to Kerala". Replies from Gemini are labelled as AI suggestions and estimates.

## 4. Behaviour and safeguards

* **System prompt** tells Gemini it is an India-first planner, to label prices as estimates, and never to claim it
  checked availability, PNR/booking status, live prices, opening hours or weather.
* **Context**: when a trip is selected, the trip's destination, dates, travellers, budget, spending so far and itinerary are sent;
  nothing else from your account.
* **History**: conversations and messages are stored (`ai_conversations`, `ai_messages`) and listed in the sidebar;
  recent messages are sent with each question.
* **Fallback**: if no key is set, the key is invalid, quota is exhausted, the network fails or Gemini times out,
  the backend answers from TravelMate's own catalogue (packing lists, budgets from estimates, best time to visit,
  "N places to visit in <state>", day-wise plans for a destination or state, cost-saving tips) and marks the reply as
  coming from the offline planner. The error is logged on the server, never shown with the key.
* **Tests**: `GeminiIntegrationTest` mocks the client to check a successful reply, the fallback when Gemini fails, and
  that no key field is returned to the browser.

## 5. Common problems

| Symptom | Fix |
|---|---|
| Always "offline planner" | Key missing or backend not restarted; check `geminiConfigured` in `/api/config/public` |
| Log: `403` / `PERMISSION_DENIED` | Key restricted or API not enabled for the project - create a key in AI Studio |
| Log: `404` model not found | Set `GEMINI_MODEL` to a model listed for your key |
| Log: `429` | Gemini quota reached - wait or check your plan; TravelMate keeps answering offline |
| "Too many AI requests" in the app | TravelMate's own per-user limit - wait a minute or raise `AI_RATE_LIMIT_PER_MINUTE` |
