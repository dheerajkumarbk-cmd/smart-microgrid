# Smart Microgrid Power Manager

A control room for a village **microgrid** (Sundarpur): solar, wind, a battery and a diesel
generator powering a hospital, a school, homes, a factory and any building you add on the map.

Every hour the controller measures supply, serves buildings in **priority order** (hospital first),
uses the **cheapest source first**, keeps a **battery reserve for the night**, and stores spare solar.
On top of that: a SQL database, a login, AI forecasting, a simulation lab and a grounded chatbot.

## Run it

Needs **Java 17 or newer**. Nothing else to install.

- **Windows:** double-click `run.bat`, then open http://localhost:8080
- **Mac / Linux:** `./run.sh`
- Different port: `run.bat --port 8090`

Sign in with the demo account: **operator** / **microgrid123** (or press *Use demo account*).

The chatbot needs a Google Gemini key in `config/gemini.properties` (`GEMINI_API_KEY=...`).
The key stays on the server. If the chosen model is busy or retired, the server tries the next one by itself.
Live weather (Open-Meteo) and the chatbot need the internet; everything else works offline.

## Pages

| Page | What it shows |
|---|---|
| Overview | status sentence, key figures, impact vs a manual operator, forecast, advice, alerts |
| Live grid | the 4 steps of the current hour, sources, buildings with on/off switches |
| Village map | survey-style map with power lines; add, edit, delete buildings |
| Simulation lab | Monte Carlo risk study (smart vs manual) and a genetic-algorithm design optimiser |
| AI & forecasts | 12-hour ridge-regression forecast, advisor, live weather |
| Reports | SQL aggregates per day, buildings by priority, CSV export |
| Buildings | the buildings table: search, sort, connect, edit, delete |
| Alerts | notifications by level |
| Settings / Help | theme, weather, auto-play, live mode, assistant status, shortcuts, glossary |

Shortcuts: **N** next hour, **P** auto-play, **T** theme, **C** chatbot, **Ctrl+K** command palette, **?** help.

## Tech stack

Java (built-in `HttpServer`), H2 database in MySQL mode over JDBC, vanilla JavaScript single-page app
with hand-drawn SVG charts, ridge regression / Monte Carlo / genetic algorithm written in Java,
Google Gemini for the chatbot. Details: [docs/scripts/07-tech-stack.md](docs/scripts/07-tech-stack.md).

## Docs

- **Presentation scripts (demo + one per teacher subject):** [docs/scripts/00-START-HERE.md](docs/scripts/00-START-HERE.md)
- HTTP API contract: [docs/API.md](docs/API.md)
- Database schema: [data/schema.sql](data/schema.sql)
- `TEAM_GUIDE.md` and `PROJECT_EXPLAINED.md` explain the original console/OOP core (version 1) in detail.
