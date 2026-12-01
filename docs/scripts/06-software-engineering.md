# Script for the Software Engineering / Project teacher

**Goal:** show we followed a proper process: a real problem, requirements, design, testing and teamwork.

Do the 5-minute demo first ([01-demo-script.md](01-demo-script.md)), then explain this part (about 5 minutes).

## 1. Problem statement (45 s)
> "Many Indian villages run on small local grids with solar, a battery and a diesel backup. When power is short,
> someone decides by hand who gets cut. If the wrong building is cut, a hospital can go dark; if the battery is
> used badly, diesel is wasted. Our software makes that decision every hour, automatically and explainably."

## 2. Requirements (1 min)
**Functional:** simulate sources and buildings hour by hour; protect critical buildings; use the cheapest source first;
store the history; add, edit and delete buildings on a map; show alerts; forecast the next 12 hours; compare
strategies; let only signed-in operators use it.

**Non-functional:** runs on any laptop with only Java installed; answers in under a second (a 300-run simulation
takes about 0.1–0.2 s); safe (hashed passwords, no SQL injection, no XSS); works offline (internet only for live
weather and the chatbot); readable code with comments.

## 3. Architecture: layers (1 min)
```
Presentation   web/ (HTML, CSS, JavaScript pages)
API layer      web/*Controller.java, AuthFilter   (HTTP + JSON)
Business       grid/, sources/, loads/, ai/, sim/, village/, notify/
Data access    db/*Repository (interfaces) + Jdbc*Repository (SQL)
Database       H2 in MySQL mode, schema in data/schema.sql
```
> "Each layer only talks to the one below it. That is why we could add the AI, the simulation lab and the login
> without rewriting the grid logic."

## 4. Process and teamwork (1 min)
- **Iterative development:** version 1 was the console simulation with 4 buildings; version 2 added the dashboard;
  version 3 added the database, map, login, AI, simulation lab and chatbot.
- **Contract first:** we wrote `docs/API.md` (the API contract) *before* coding, so the front-end and back-end
  could be built in parallel.
- **Who did what:** fill in your names here.

| Member | Area |
|---|---|
| Member 1 | Grid logic & OOP (sources, loads, controller) |
| Member 2 | Database, login and reports |
| Member 3 | AI, forecasting and simulation lab |
| Member 4 | Web dashboard, map and chatbot |

## 5. Testing (1 min)
- **Validation against the original:** the 19:00 decisions of the new version match the first version exactly.
- **API testing:** each endpoint was called with good and bad input (wrong type, overlapping building, missing login → 401).
- **Simulation sanity checks:** the smart controller with "live rules" reproduces the live dashboard hour by hour.
- **An honest result we found by testing:** our first night-reserve rule saved fuel money but cut *more* energy than a
  manual operator. We measured 6 variants over 200 random months and changed it to a cautious rule that keeps the
  lights on at least as well as the manual operator and protects the hospital much better. Testing changed the design.
- **Manual end-to-end test:** login → map → add building → run to 20:00 → load shedding → simulation → chatbot, in light and dark mode.

## 6. Limitations and future work (30 s)
Real meters instead of simulated ones (IoT); more user roles; WebSockets for live updates; deploying on a
cloud server with HTTPS; a mobile app for the operator.

## Likely questions
| Question | Answer |
|---|---|
| Which SDLC model? | Iterative / incremental: three working versions, each adding features. |
| How did you split the work? | By layer and module, with the API contract as the agreement between them. |
| How do you know it works? | API tests with good/bad input, comparison with version 1, simulation checks, and the live demo. |
| What was the hardest part? | Balancing cost against reliability in the battery strategy: testing showed the first idea was wrong. |
