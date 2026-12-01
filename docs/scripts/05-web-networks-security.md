# Script for the Web Technology / Computer Networks / Security teacher

**Goal:** show how the browser and the Java server talk, and how the app is protected.

Do the 5-minute demo first ([01-demo-script.md](01-demo-script.md)), then explain this part (about 5–7 minutes).

## 1. Architecture: client and server (1 min)
```
Browser (HTML + CSS + JavaScript)  ── HTTP / JSON ──►  Java server (port 8080)  ── JDBC ──►  H2 database
                                                              │
                                                              ├─ HTTPS ─► Open-Meteo (live weather)
                                                              └─ HTTPS ─► Google Gemini (chatbot)
```
> "The front end is a **single-page application**: one `index.html`, and JavaScript modules swap the pages
> (the part after `#/` in the address). The back end is Java's built-in `HttpServer`. They talk with a **REST API**
> that sends **JSON**."

## 2. REST API (1.5 min)
Open the browser **DevTools → Network** tab, click **Next hour**, and show the request.
| Method | Path | Does |
|---|---|---|
| POST | `/api/auth/login` | sign in |
| GET | `/api/state` | the whole grid now |
| GET/POST | `/api/next` | advance one hour |
| GET / POST / PUT / DELETE | `/api/buildings[/id]` | list / add / edit / delete a building |
| GET | `/api/ai/forecast` | 12-hour forecast |
| POST | `/api/sim/montecarlo` | run a simulation |
| POST | `/api/assistant/chat` | ask the chatbot |

> "We use the right **HTTP methods** and **status codes**: 200 OK, 201 Created, 400 bad input, 401 not signed in,
> 404 not found, 405 wrong method." The full list is in `docs/API.md`.

## 3. Login and sessions (1.5 min)
Code: `auth/PasswordHasher.java`, `auth/AuthService.java`, `web/AuthFilter.java`.
- Password hashing: **PBKDF2-HMAC-SHA256, 120,000 iterations, random salt per user.** Plain passwords are never stored.
- After login the server creates a random **256-bit token**, stores it in the `sessions` table (8-hour expiry) and sends it as a cookie:
  `mg_session=...; HttpOnly; SameSite=Lax; Path=/`
  - **HttpOnly:** JavaScript cannot read the cookie, so an XSS attack cannot steal it.
  - **SameSite=Lax:** other websites cannot send requests with it (protects against CSRF).
- `AuthFilter` checks the cookie on **every** `/api/*` request. Without it: `401 Please sign in`.
  Demo: open http://localhost:8080/api/state in a private window and you get 401.

## 4. Other protections (1 min)
| Threat | Protection |
|---|---|
| SQL injection | `PreparedStatement` with `?` everywhere |
| XSS (script in a building name) | the front end's `html` template escapes every value (`web/js/core/dom.js`) |
| Stealing the AI key | the Gemini key stays in `config/gemini.properties` on the server; it is never sent to the browser and the static file server does not serve that folder |
| Directory traversal (`/../`) | the static file handler only serves files inside `web/` |
| Bad input | the server validates every field (type, range, overlap on the map) and returns 400 with a clear message |

## 5. Calling other services (45 s)
> "The server is also a **client**: it calls Open-Meteo over HTTPS for real weather, with a timeout, a cache,
> and a fallback when there is no internet. It calls Google Gemini with the key in a header (`x-goog-api-key`),
> never in the URL, so it does not appear in logs."

## 6. Front-end features (30 s)
Responsive layout, light/dark theme (CSS variables), keyboard shortcuts (Ctrl+K command palette), accessible
labels (ARIA), SVG charts drawn by our own code, a map drawn in SVG, and browser speech recognition for the chatbot.
No front-end framework: plain ES modules.

**Why these map colours?** The demand heat layer uses **viridis** (the matplotlib default): it is perceptually
uniform, so equal steps in kW look equal; its lightness rises steadily, so it still reads in greyscale or on a
weak projector; and colour-blind viewers can read it. The colour range is fixed at 0–80 kW, so a colour means the same kW at
every hour. Land types follow normal map conventions (water blue, vegetation green, fields ochre), with
lightness spaced in clear steps so they separate in dark mode too.

## Likely questions
| Question | Answer |
|---|---|
| Why no React/Spring? | To show we understand the basics: HTTP, routing, JSON and SQL done by hand. It also runs with only Java installed. |
| Is it HTTPS? | Locally it is HTTP on localhost. In production we would put it behind HTTPS (a reverse proxy); the cookie would then also get `Secure`. |
| Stateless or stateful? | REST calls are stateless except the session cookie; the session lives in the database, so a restart keeps people logged in until expiry. |
| How does the page update live? | It polls the server: notifications every 2 seconds, and the state after each action. WebSockets would be the next step. |
| What is the OSI view? | HTTP (application) over TCP (transport) over IP; the server listens on TCP port 8080 on localhost. |
