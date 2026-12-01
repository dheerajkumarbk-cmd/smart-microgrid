# Tech stack (everyone should know this table)

| Layer | Technology | Why we chose it |
|---|---|---|
| Language (back end) | **Java 17+** (tested on Java 25) | OOP subject; runs everywhere |
| Web server | Java's built-in **`com.sun.net.httpserver.HttpServer`** | No framework needed; we wrote the routing ourselves |
| Database | **H2 2.2.224 in MySQL mode**, file `data/db/microgrid.mv.db` | SQL database with no installation; same SQL as MySQL |
| DB access | **JDBC** + `PreparedStatement`, Repository pattern | Standard Java; safe from SQL injection |
| Front end | **HTML5, CSS3, JavaScript (ES modules)** | Single-page app with no framework |
| Charts & map | **SVG drawn by our own JavaScript** | No chart library; full control of the look |
| Fonts | Libre Baskerville, Almarai, JetBrains Mono (stored locally in `web/fonts`) | Works offline |
| Data format | **JSON** over a **REST API** | Simple and readable |
| Login security | **PBKDF2-HMAC-SHA256** (120,000 rounds, salt), HttpOnly session cookie | Industry standard password storage |
| AI: forecasting | **Ridge regression**, written by us in Java | Explainable, no ML library needed |
| AI: risk | **Monte Carlo** simulation with a Markov-chain weather model | Measures risk, not just one day |
| AI: optimisation | **Genetic algorithm** (+ simulated annealing) | Searches the best equipment sizes |
| AI: chatbot | **Groq** (gpt-oss-120b) → **Google Gemini** → **local Llama 3.2 3B via Ollama**, grounded with live grid data | Fast cloud answers, with an offline fallback on the laptop's GPU |
| Live data | **Open-Meteo API** (free, no key) | Real weather for the village location |
| Voice | Browser **Web Speech API** | Speak to the chatbot, hear the reply |
| Build / run | `run.bat` (Windows) / `run.sh` (Mac/Linux): `javac` then `java` | No Maven/Gradle needed |

**Size:** about 140 Java classes (~9,000 lines) and ~5,000 lines of HTML/CSS/JavaScript.

**One-line answer to "What is your tech stack?":**
> "Plain Java with its built-in HTTP server, an H2 SQL database in MySQL mode over JDBC, and a vanilla JavaScript
> single-page dashboard. The AI parts (ridge regression, Monte Carlo and a genetic algorithm) are written by us in Java,
> and the chatbot uses Groq, Gemini or a local Llama model (whichever is available) with our live grid data as context."

## Folder map
```
smart-microgrid/
  run.bat / run.sh        start the app
  src/microgrid/          Java code
    grid/  sources/  loads/      the hourly controller (OOP core)
    db/                          SQL repositories
    auth/                        login, password hashing
    ai/                          forecasting, advisor, anomaly detection
    sim/                         Monte Carlo, genetic algorithm, impact
    assistant/                   chatbot: Groq, Gemini, local Ollama (provider chain)
    live/                        Open-Meteo weather, prices
    village/                     map and building placement rules
    notify/                      alerts (Observer pattern)
    web/                         HTTP server, routing, controllers
  web/                    the dashboard (HTML, CSS, JS)
  data/                   schema.sql, database file, map, prices
  config/*.properties     AI keys and provider order (stay on this PC)
  lib/h2-2.2.224.jar      the database engine
  docs/                   API contract and these scripts
```
