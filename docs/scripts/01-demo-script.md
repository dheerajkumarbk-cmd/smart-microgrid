# Demo script (same for every teacher, about 5 minutes)

One person drives the laptop; one person talks. **Bold** = what to click. "Quotes" = what to say.

---

### 1. Landing page (20 s)
Open http://localhost:8080.
> "This is the Smart Microgrid Power Manager. It controls the electricity of a village called Sundarpur,
> with solar, wind, a battery and a diesel generator."

**Sign in** → **Use demo account** → **Sign in**.
> "The app has a real login. The password is stored as a secure hash in the database, never as plain text."

### 2. Overview (40 s)
> "This is the control room. At 08:00 it is sunny, so solar covers everything: all 4 buildings are powered,
> about 80% of the power is clean, and nothing comes from diesel."

Point at the **Impact of the smart controller** panel:
> "Here we compare our controller with a manual operator over 200 simulated months.
> The biggest win is that the hospital stays powered much more often."

### 3. Live grid: the four steps (60 s)
Click **Live grid** in the sidebar.
> "Every hour the controller runs four steps. Step 1: measure what each source can give.
> Step 2: rank buildings by priority: hospital first, factory last.
> Step 3: take power from the cheapest source first: solar and wind are free, the battery costs a little wear, diesel is the last resort.
> Step 4: store the leftover solar in the battery."

Press **Next hour** (top bar) about 10 times, or press **N** on the keyboard, until the clock reaches **19:00–20:00**.
> "Now the sun has gone down. Look: **Load shedding**. The textile factory is cut, but the hospital,
> the school and the homes still have power. That is the priority rule working."

### 4. Village map (40 s)
Click **Village map**.
> "This is the village drawn like a survey map. The coloured lines show power flowing from the sources
> to each building. A cut building is shown in orange."

Click **Add building**, choose a type (for example **Shop**), click an empty square, type a name and save.
> "We just added a building. It is saved in the database and the controller includes it from the next hour."

### 5. AI & forecasts (30 s)
Click **AI & forecasts**.
> "Our machine-learning model predicts demand and solar output for the next 12 hours.
> The shaded area is a predicted shortage, and the advisor tells the operator what to do
> before it happens, for example 'charge the battery before 18:00'."

### 6. Simulation lab (40 s)
Click **Simulation lab** → **Run simulation**.
> "One day is not enough to judge a controller, so we run 300 random weeks with random weather,
> random demand and random breakdowns. It takes less than a second."

Click **Find best design**.
> "A genetic algorithm searches for the best size of solar, battery and diesel. Today the village has
> power cuts in about 28% of hours. The design it finds brings that close to zero at a lower yearly cost."

### 7. Chatbot (30 s, optional, needs the internet)
Click **Ask the grid** (bottom right) and ask: *"Why was the factory cut?"*
> "The chatbot uses Google Gemini, but we send it the live grid data first, so it answers about *our* grid,
> not in general. The API key stays on the server and never reaches the browser."

### 8. Close (10 s)
> "So: Java for the logic, a SQL database for the data, AI for forecasting and planning, and a web
> dashboard to operate it. Now I'll explain the part related to your subject."

Then switch to the script for that teacher.
