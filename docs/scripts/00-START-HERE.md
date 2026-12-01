# Start here: presentation scripts

We show **the same project** to every teacher. Only the **angle** changes.
The demo stays the same; the explanation after it focuses on that teacher's subject.

| Teacher / subject | Script to use | Main thing to prove |
|---|---|---|
| Any teacher (first 5 minutes) | [01-demo-script.md](01-demo-script.md) | The app works and solves a real problem |
| DBMS | [02-dbms.md](02-dbms.md) | Proper schema, keys, constraints, SQL, transactions |
| OOP / Java | [03-oop-java.md](03-oop-java.md) | Classes, inheritance, polymorphism, interfaces, design patterns |
| AI / ML | [04-ai-ml.md](04-ai-ml.md) | Forecasting, anomaly detection, Monte Carlo, genetic algorithm, LLM |
| Web tech / Networks / Security | [05-web-networks-security.md](05-web-networks-security.md) | REST API, HTTP, cookies, login, hashing, XSS protection |
| Software Engineering / Project | [06-software-engineering.md](06-software-engineering.md) | Requirements, architecture, testing, teamwork |

The tech stack summary is in [07-tech-stack.md](07-tech-stack.md). Everyone in the team should know it.

## Before every presentation (5 minutes)

1. Double-click `run.bat` in the project folder. Wait for `Open : http://localhost:8080`.
2. Open http://localhost:8080 in Chrome. Click **Sign in**, then **Use demo account**, then **Sign in**.
   (Username `operator`, password `microgrid123`.)
3. Go to **Settings** and press **Start a new day at 08:00**, so the demo always starts the same way.
4. Check the chatbot: press **Ask the grid** (bottom right) and ask "What is the battery level?".
   If it says Gemini is busy, the rest of the app still works. Just say "the chatbot needs the internet" and move on.
5. Pick light or dark mode (press **T**). Light mode is easier to see on a projector.

## The 30-second pitch (everyone must be able to say this)

> "A microgrid is a small power network for one village. Ours has solar, wind, a battery
> and a diesel generator, and buildings like a hospital, a school, homes and a factory.
> Every hour our Java program measures how much power there is, gives it to the most
> important buildings first, uses the cheapest source first, and stores extra solar
> in the battery. When there is not enough power, the factory is cut first and the
> hospital stays on. On top of that we added a database, a login, AI forecasting,
> a simulation lab and a chatbot that answers questions about the live grid."

## If something goes wrong during the demo

| Problem | What to do |
|---|---|
| Page is blank | Press Ctrl+F5. If it is still blank, close the black window and run `run.bat` again. |
| "Cannot reach the server" | The black `run.bat` window was closed. Run it again. |
| Chatbot error | Needs the internet and Google's servers. Say so and continue; it is optional. |
| Live weather "unavailable" | Same: it needs the internet. The simulation works without it. |
| Port 8080 busy | Run `run.bat --port 8090` from a terminal and open http://localhost:8090 |
