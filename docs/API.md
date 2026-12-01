# Smart Microgrid: HTTP API contract

All responses are JSON (`Content-Type: application/json; charset=utf-8`).
Errors: HTTP 4xx/5xx with body `{"error": "plain English message"}`.
Numbers are plain JSON numbers (kW, %, Rs). Hours are 0–23 (simulated clock).
Request bodies (POST/PUT) are JSON.

## Existing simulation endpoints (keep working, unchanged shapes + additions noted)

| Method | Path | Does |
|---|---|---|
| GET | `/api/state` | full grid state (below) |
| GET | `/api/next` | advance one hour, returns state |
| GET | `/api/reset` | new day at 08:00 (buildings stay as stored in the DB), returns state |
| GET | `/api/weather?value=SUNNY\|CLOUDY\|STORMY` | set weather, returns state |
| GET | `/api/toggle?name=<building name>` | connect/disconnect a building, returns state |

State shape (as today) `{hour, weather, report{...decisions, dispatches...}, sources[], loads[], history[]}`.
**Addition:** every item in `loads[]` also has `"id"` (database id, integer) and `"ratedKw"`. `loads[]` contains
ALL buildings, including ones added on the map (there can be many, not just 4).
**Addition:** top level has `"liveMode": true|false` (true when the weather follows real live weather).

## Village map (DBMS-backed)

### GET `/api/map`
```json
{
  "village": { "name": "Sundarpur", "district": "Pune, Maharashtra", "lat": 18.52, "lon": 73.86, "width": 24, "height": 16 },
  "substation": { "x": 12, "y": 8 },
  "roads":    [ { "x1": 0, "y1": 8, "x2": 23, "y2": 8 } ],
  "features": [ { "kind": "pond|trees|field|park", "x": 2, "y": 2, "w": 3, "h": 2 } ],
  "sources":  [ { "name": "Rooftop Solar Farm", "type": "Solar|Wind|Battery|Diesel", "x": 3, "y": 11, "w": 3, "h": 2,
                  "output": 135.0, "available": 193.0, "capacity": 200.0, "running": false, "chargePercent": 91.0 } ],
  "buildings": [ { "id": 1, "name": "City Hospital", "type": "Hospital", "x": 15, "y": 4, "w": 2, "h": 2,
                   "ratedKw": 30.0, "demand": 30.0, "priority": "Critical", "priorityRank": 1,
                   "connected": true, "powered": true, "notes": "24x7 emergency ward", "createdAt": "2026-11-25T14:30:00" } ]
}
```
Grid coordinates are tiles (0..width-1, 0..height-1); `w`/`h` = footprint in tiles. Buildings must not overlap
each other, roads, features or sources (server validates).

### GET `/api/building-types`
```json
[ { "type": "Hospital", "priority": "Critical", "priorityRank": 1, "defaultRatedKw": 30, "w": 2, "h": 2,
    "description": "Needs steady power 24 hours a day" } ]
```
Types: Hospital (Critical), School (High), WaterPump (High), Home (Medium), Shop (Medium), Factory (Low), StreetLights (High).

### POST `/api/buildings`   body `{ "name": "Gram Panchayat Office", "type": "Shop", "x": 5, "y": 3, "ratedKw": 12, "notes": "optional" }`
→ `201` with the created building (same shape as in `/api/map`). `400` on bad type, overlap, out of bounds, duplicate name, ratedKw <= 0 or > 500.

### PUT `/api/buildings/{id}`   body: any of `{ "name", "ratedKw", "x", "y", "notes" }` → `200` updated building.
### DELETE `/api/buildings/{id}` → `200 {"ok": true}`; `404` if missing.
### POST `/api/buildings/{id}/toggle` → `200` updated building (connected flipped).

## Notifications (DBMS-backed)

### GET `/api/notifications?after=<id>` (after optional, default 0)
```json
{ "unread": 3, "items": [ { "id": 42, "level": "INFO|WARN|CRITICAL", "title": "Load shedding started",
  "message": "Textile Factory cut off at 19:00 - needs 60 kW, only 40 kW left.", "hour": 19,
  "createdAt": "2026-11-25T14:31:05", "read": false } ] }
```
Newest first, at most 50 items, only ids > after.

### POST `/api/notifications/read-all` → `{"ok": true}`

Raised automatically by the backend for: load shedding started/ended, battery low (<20%) / full, diesel started,
building added/removed/edited, AI predicted shortage, anomaly detected, live weather connected/failed.

## AI (in Java, offline)

### GET `/api/ai/forecast`
```json
{ "fromHour": 19, "horizon": 12,
  "model": { "name": "Ridge regression on hour-of-day + weather features", "trainedOnHours": 720, "maeKw": 3.4 },
  "points": [ { "hour": 20, "demand": 138.0, "solar": 0.0, "wind": 8.1, "renewable": 8.1,
                "capacity": 118.0, "shortage": 20.0, "batteryPercent": 12.0 } ] }
```
### GET `/api/ai/advice`
```json
{ "items": [ { "severity": "INFO|WARN|CRITICAL", "title": "Shortage expected at 19:00",
               "detail": "Forecast demand 138 kW vs 118 kW available. Keep the battery above 80% by 17:00 or move the factory shift earlier.",
               "atHour": 19 } ] }
```

## Live data

### GET `/api/live/weather`
```json
{ "available": true, "source": "Open-Meteo", "location": { "name": "Sundarpur", "lat": 18.52, "lon": 73.86 },
  "temperatureC": 27.4, "cloudCoverPct": 40, "windKmh": 12.0, "solarWm2": 610.0,
  "mappedWeather": "SUNNY", "fetchedAt": "2026-11-25T14:30:00Z", "liveMode": false }
```
On failure: `{ "available": false, "error": "...", "liveMode": false }` (HTTP 200, so the UI can show it).

### POST `/api/live/mode?enabled=true|false` → same shape as `/api/live/weather` with `liveMode` updated.
When enabled, the grid's weather is set from the live mapping now and on every `/api/next`.

### GET `/api/live/prices`
```json
{ "dieselRsPerLitre": 90.5, "dieselRsPerKwh": 25.0, "gridTariffRsPerKwh": 8.5,
  "source": "Configured values (no free live price API)", "asOf": "2026-11-25" }
```

---------------------------------------------------------------------------------------------------
# ADDED (round 2): login, simulation lab, impact, assistant

## Auth (demo login, one role: Operator). Backend agent owns this.
Users live in a `users` table (username UNIQUE, display_name, role, password_hash = PBKDF2WithHmacSHA256 + per-user salt).
Seeded demo account: username `operator`, password `microgrid123` (shown on the login page as "Use demo account").
Sessions: random 256-bit token in an HttpOnly cookie `mg_session` (SameSite=Lax), stored server-side (`sessions` table, 8 h expiry).
- POST `/api/auth/login` body `{ "username": "...", "password": "..." }` -> `200 { "user": { "username", "displayName", "role" } }` + Set-Cookie; `401 {"error":"Wrong username or password"}`
- POST `/api/auth/logout` -> `{ "ok": true }` (clears cookie)
- GET `/api/auth/me` -> `200 { "user": {...} }` or `401`
Every other `/api/*` endpoint returns `401 {"error":"Please sign in"}` without a valid session.
Static files (web/) are public (the landing + login pages must load without a session).

## Simulation lab (Monte Carlo + optimiser). Mounted at /api/sim/ -> `new microgrid.sim.SimulationApiHandler(Microgrid grid, Notifier notifier)`.
### POST `/api/sim/montecarlo`
Body (all optional): `{ "runs": 500, "days": 7, "solarKw": 200, "batteryKwh": 300, "dieselKw": 50, "weather": { "sunny": 0.6, "cloudy": 0.3, "stormy": 0.1 }, "demandNoisePct": 8, "failureRatePct": 2, "seed": 42 }`
(defaults = the current grid). Runs N random scenarios (Markov weather, demand noise, random equipment outages) with the SMART controller and with a BASELINE controller (no priorities: cuts buildings in a fixed order, no battery strategy, diesel first when short).
```json
{ "runs": 500, "days": 7, "elapsedMs": 180,
  "smart":    { "lolpPct": 6.1, "unservedKwhMean": 410.0, "criticalOutageHoursMean": 0.0, "costRsMean": 19800, "costRsP5": 12100, "costRsP95": 31000,
                "dieselHoursMean": 38.0, "co2KgMean": 1300, "renewableSharePct": 71.0,
                "costHistogram": [ { "from": 10000, "to": 12000, "count": 21 } ],
                "perBuildingOutageHours": [ { "name": "Textile Factory", "hoursMean": 21.4 } ] },
  "baseline": { ...same fields... },
  "improvement": { "costRsSaved": 5200, "unservedKwhAvoided": 160, "criticalOutageHoursAvoided": 9.5, "co2KgAvoided": 420, "dieselHoursAvoided": 14 } }
```
### POST `/api/sim/optimize`
Body (optional): `{ "objective": "balanced|cost|reliability", "generations": 40, "population": 30, "solarKwRange": [50, 400], "batteryKwhRange": [0, 800], "dieselKwRange": [0, 120], "capexRsPerKw": {...}, "seed": 7 }`
Genetic algorithm over (solarKw, batteryKwh, dieselKw); each candidate scored with a short Monte Carlo (e.g. 60 runs x 7 days): fitness = annualised capex + operating cost + penalty x unserved energy (+ big penalty for critical outages).
```json
{ "best": { "solarKw": 260, "batteryKwh": 520, "dieselKw": 40, "costRsPerYear": 812000, "lolpPct": 0.8, "criticalOutageHours": 0 },
  "current": { "solarKw": 200, "batteryKwh": 300, "dieselKw": 50, "costRsPerYear": 990000, "lolpPct": 6.1, "criticalOutageHours": 0 },
  "convergence": [ { "generation": 0, "bestFitness": 1.9e6, "meanFitness": 2.6e6 } ],
  "pareto": [ { "solarKw": 220, "batteryKwh": 400, "dieselKw": 50, "costRsPerYear": 870000, "lolpPct": 2.1 } ],
  "elapsedMs": 2400 }
```
### POST `/api/sim/apply` body `{ "solarKw", "batteryKwh", "dieselKw" }` -> applies sizes to the live grid (optional; may return 501 if not supported).
### GET `/api/sim/impact`
Business value of the product, computed from a Monte Carlo of the current grid (cached): smart vs baseline over a month.
```json
{ "period": "30 days", "dieselLitresSaved": 1450, "rupeesSaved": 131000, "criticalOutageHoursAvoided": 38,
  "unservedKwhAvoided": 4800, "co2KgAvoided": 3800, "operatorHoursSaved": 60,
  "assumptions": [ "Operator would spend 2 minutes per manual switching decision", "Diesel Rs 90.5 per litre" ] }
```

## Assistant (Gemini chatbot). Mounted at /api/assistant/ -> `new microgrid.assistant.AssistantApiHandler(Microgrid grid, Notifier notifier)`.
Key and model read from `config/gemini.properties` (GEMINI_API_KEY, GEMINI_MODEL) at request time (no restart needed); the key never reaches the browser.
- GET `/api/assistant/status` -> `{ "configured": true, "model": "gemini-2.5-flash" }`
- POST `/api/assistant/chat` body `{ "message": "Why was the factory cut?", "history": [ { "role": "user|assistant", "text": "..." } ] }`
  -> `{ "reply": "...", "model": "...", "grounded": true }`. The backend injects the live grid state, the current hour's decisions, the AI forecast/advice and a short project glossary into the prompt so answers are about THIS grid. If not configured: `200 { "reply": null, "error": "Gemini API key not set. Add it to config/gemini.properties." }`.

# ADDED by the backend (database + village map)

## Notes on existing endpoints
- `/api/next`, `/api/reset`, `/api/weather`, `/api/toggle` accept **GET and POST**.
- Wrong method on a known path -> `405` (with an `Allow` header); unknown `/api/...` path -> `404`.
- `/api/map`: every road and feature also has a `"name"` (e.g. "Main Road", "Village Pond"). In `sources[]`,
  `chargePercent` is a number for the battery and `null` for the others; `running` is true when the source gives power.
- `/api/map` `buildings[]`: `notes` may be `null`.
- POST `/api/buildings`: `ratedKw` is optional (default = the type's `defaultRatedKw`); the footprint `w`/`h` comes
  from the type. `type` is matched without case ("waterpump" works). `x`/`y` must be whole numbers.
- PUT `/api/buildings/{id}`: send `"notes": ""` to clear the notes. `400` for invalid values, `404` for an unknown id.

## GET `/api/buildings` -> array of buildings (same shape as `buildings[]` in `/api/map`)
## GET `/api/buildings/{id}` -> one building, `404` if missing

## GET `/api/reports/summary?days=7`
Aggregate SQL over the `hourly_readings` table (one row is saved after every simulated hour).
`days` (optional, 1-365, default 7) = how many of the most recent simulated days to list.
kWh values are sums of hourly kW readings.
```json
{ "days": [ { "day": 2, "hours": 15, "demandKwh": 1896.0, "suppliedKwh": 1601.0, "unmetKwh": 295.0,
              "costRs": 3742.88, "co2Kg": 110.17, "shortageHours": 6, "avgRenewablePercent": 61.01,
              "minBatteryPercent": 0.0 } ],
  "totals": { "hours": 19, "demandKwh": 2108.0, "suppliedKwh": 1813.0, "unmetKwh": 295.0, "costRs": 8153.53,
              "co2Kg": 251.31, "shortageHours": 6, "avgRenewablePercent": 51.7, "minBatteryPercent": 0.0 },
  "buildingsByPriority": [ { "priority": "Critical", "priorityRank": 1, "buildings": 1, "connected": 1, "ratedKw": 30.0 } ],
  "buildingsSeededAt": "2026-11-25T14:45:56" }
```
`days` is newest first. `shortageHours` = hours where supplied < demand. `buildingsByPriority` is a JOIN of
`buildings` and `building_types` grouped by priority.

## Auth details
- Login body fields are both required; anything wrong -> `401 {"error":"Wrong username or password"}`.
- `/api/auth/login` and `/api/auth/logout` work without a session; every other `/api/*` path (including
  `/api/ai/`, `/api/live/`, `/api/sim/`, `/api/assistant/`) needs the `mg_session` cookie.
- Cookie: `mg_session=<64 hex chars>; Path=/; HttpOnly; SameSite=Lax; Max-Age=28800`. Logout sends `Max-Age=0`.
