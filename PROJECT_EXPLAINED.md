> **Note:** this file explains the OOP core from version 1 (sources, loads, the hourly controller), which is still the heart of the project.
> For the full current version (database, login, map, AI, simulation lab, chatbot) and the presentation scripts per teacher, see [docs/scripts/00-START-HERE.md](docs/scripts/00-START-HERE.md).

# Smart Microgrid Power Manager: The Complete Explanation

*Read this from top to bottom once. By the end, you should be able to explain the whole project to anyone.*

---

## Part 1: What is this project? (the big picture)

Imagine a small village that **does not depend on the government power line**. It makes its own
electricity and shares it among its own buildings. This small, self-run power network is called a
**microgrid**.

Our project is a **computer program that acts as the "brain" of this microgrid.**
Every hour of the day it answers two questions:

1. **Where should the electricity come from?** (sun, wind, battery or diesel)
2. **Who should get the electricity?** (and who gets cut off if there isn't enough)

The program is written in **Java** using **Object-Oriented Programming (OOP)**.
A **website (dashboard)** shows what the program decides, live, with animations.

> **One-line summary:** *"Our program manages a village's power. It uses free solar and wind first,
> saves extra power in a battery, uses diesel only when needed, and when power is short it cuts the
> least important building first so the hospital never goes dark."*

---

## Part 2: Why is this a real engineering problem?

- In India, almost everyone has seen **power cuts** (load shedding). They happen when the
  **demand** (power people want) is more than the **supply** (power available).
- Solar and wind are **free and clean**, but they **are not always available**. There's no sun at
  night, and wind is weak on calm days.
- So real power companies need a smart system that:
  - stores extra energy when there's too much (battery),
  - uses costly backup only when needed (diesel),
  - and, if it *must* cut power, cuts the **least important** places first.

That is exactly what our program does. Real "energy management systems" in microgrids, solar
plants and campuses follow these same ideas, just at a bigger size.

---

## Part 3: Key words, in simple language

| Word | Simple meaning | Example |
|---|---|---|
| **Microgrid** | A small power network that runs on its own | Our village |
| **kW (kilowatt)** | How much power is flowing **right now** (like speed) | The hospital needs 30 kW |
| **kWh (kilowatt-hour)** | How much **energy** is stored or used over time (like distance) | The battery stores 300 kWh |
| **Source** | Something that **gives** electricity | Solar panel |
| **Load** | Something that **uses** electricity | A building |
| **Demand** | Total power all buildings want | 135 kW at noon |
| **Supply** | Total power actually given | 78 kW at 7 pm |
| **Load shedding** | Cutting power to some buildings when supply is short | Factory cut at 7 pm |
| **Priority** | How important a building is | Hospital = Critical |
| **Merit order** | Use the **cheapest** source first, the costliest last | Solar → Wind → Battery → Diesel |
| **Renewable** | Clean energy that never runs out | Sun, wind |
| **Curtailment** | Clean energy **wasted** because it can't be used or stored | Battery full on a sunny afternoon |

**kW vs kWh trick:** kW is like the **speed** of a car (km/h), and kWh is like the **distance**
travelled (km). If you give 60 kW for 1 hour, you've used 60 kWh.

---

## Part 4: The village: who is in it

### 4.1 The 4 power sources (they GIVE electricity)

| Source | Max power | Cost per unit (kWh) | When it works | Pollution |
|---|---|---|---|---|
| ☀️ **Solar Farm** | 200 kW | ₹0 (sunlight is free) | Only 6 am – 6 pm, strongest at noon, weak when cloudy | None |
| 🌬️ **Wind Turbine** | 40 kW | ₹0 (wind is free) | Day and night, strongest in a storm | None |
| 🔋 **Battery Bank** | 60 kW in/out, stores 300 kWh | ₹1 (small wear and tear) | Whenever it has charge stored | None |
| 🛢️ **Diesel Generator** | 50 kW | ₹25 (fuel is costly) | Always, as the last backup | 0.8 kg CO₂ per unit |

**How each source decides its power (simple version):**

- **Solar:** zero at night. In the day it follows the sun's height: low in the morning, full at
  noon, low again in the evening. Then it's multiplied by the weather: Sunny = 100%,
  Cloudy = 35%, Stormy = 10%.
- **Wind:** works all the time. Its strength depends on the weather: Sunny = 25% (calm),
  Cloudy = 50%, Stormy = 95%. It also goes up and down a little through the day, like real wind.
- **Battery:** can give at most 60 kW at a time, and never more than what's stored inside.
  It starts the day 40% full.
- **Diesel:** can always give its full 50 kW, but it's expensive and polluting, so it's used **last**.

### 4.2 The 4 buildings (they USE electricity)

| Building | Priority | Power it needs |
|---|---|---|
| 🏥 **City Hospital** | **Critical** (1st) | 30 kW, all day and all night (life support can't stop) |
| 🏫 **Government School** | **High** (2nd) | 25 kW from 8 am to 4 pm (classes); 3 kW otherwise (security lights) |
| 🏘️ **Residential Colony** (homes) | **Medium** (3rd) | 10 kW at night, 20 kW in the day, **45 kW in the evening 6–10 pm** (lights, TV, cooking) |
| 🏭 **Textile Factory** | **Low** (4th) | 60 kW during the work shift (6 am – 9 pm); 10 kW otherwise |

The factory uses the most power but is the **least important** for people's lives, so it is
the **first to be cut**. The hospital is **never** cut.

---

## Part 5: How the program thinks: the 4 steps every hour

Every time the clock moves forward one hour, the program runs these **4 steps**.
This is the **heart of the whole project**.

### Step 1: "How much power do we have?"
The program asks **every source**: *"How much can you give right now?"*
Each source answers in its own way (solar looks at the sun, wind at the weather, the battery at
its charge, diesel always says 50). It adds up all the answers to get the **total available power**.

### Step 2: "Who gets the power?" (load shedding)
The program lines up the buildings **by priority**: Hospital → School → Homes → Factory.
It goes down the line:
- If the building's need **fits** in the remaining power → give it power ✅ and subtract.
- If it **doesn't fit** → **cut it off** ❌ and move to the next one.

### Step 3: "Take the power from the cheapest source first" (merit order)
Now it knows how much power is actually being used. It takes that amount from the sources
in order of **cost**: Solar (₹0) → Wind (₹0) → Battery (₹1) → Diesel (₹25).
So diesel only runs if everything cheaper has already been used up.

### Step 4: "Save the extra"
If solar and wind produced **more** than was needed, the extra goes into the **battery**
(maximum 60 kW per hour, and only until it's 100% full).
If even the battery can't take it, that clean energy is **wasted** (curtailment), and the log says so.

Then it records everything (demand, supply, cost, CO₂, battery %) in an **hour report** and
shows it on the website.

---

## Part 6: Two worked examples (follow the numbers)

### Example A: 12:00 noon, Sunny ☀️

**Step 1: available power**
- Solar: full sun at noon → **200 kW**
- Wind: calm day → about **6 kW**
- Battery: up to **60 kW**
- Diesel: **50 kW**
- **Total available ≈ 316 kW**

**Step 2: who gets power** (demand = 30 + 25 + 20 + 60 = **135 kW**)
- Hospital 30 ✅ → School 25 ✅ → Homes 20 ✅ → Factory 60 ✅ → **everyone powered**

**Step 3: where it comes from**
- 135 kW is needed, and solar alone can give 200, so **all 135 kW comes from solar**.
- Battery and diesel are not used. **Cost = ₹0, CO₂ = 0 kg.** 🌱

**Step 4: save the extra**
- Solar + wind could give about 206 kW, but only 135 was used → about **71 kW extra**.
- The battery can take max 60 kW per hour → **60 kW stored**.
- About 11 kW can't be stored → **wasted** (curtailment).

### Example B: 19:00 (7 pm), Sunny but the sun has set 🌙

**Step 1: available power**
- Solar: sun has set → **0 kW**
- Wind: about **8 kW**
- Battery: has charge, gives max **60 kW**
- Diesel: **50 kW**
- **Total available ≈ 118 kW**

**Step 2: who gets power** (demand = 30 + 3 + 45 + 60 = **138 kW**, which is more than 118!)
- Hospital 30 ✅ (left: 88)
- School 3 ✅ (left: 85)
- Homes 45 ✅ (left: 40)
- Factory needs 60, but only 40 is left ❌ → **FACTORY CUT OFF**
- Power used = 30 + 3 + 45 = **78 kW**

**Step 3: where it comes from** (need 78 kW)
- Solar 0 → Wind gives 8 (left: 70) → Battery gives 60 (left: 10) → **Diesel gives 10**
- **Cost = 60 × ₹1 + 10 × ₹25 = ₹310** (about ₹307 on screen, because wind gives a fraction over 8 kW)
- **CO₂ = 10 × 0.8 = about 8 kg** (from diesel only)

**Step 4:** no extra solar/wind → nothing to store.

👉 This is the most important moment to show in the demo: **the factory is cut, the hospital stays on.**

---

## Part 7: The story of one full day (Sunny)

| Time | What happens |
|---|---|
| **8 am** | Sun is rising. Solar is not yet full, so the battery helps a little. Everyone has power. |
| **9 am – 3 pm** | Strong sun. Solar powers everything **for free**. The extra charges the battery, which reaches **100%** around 1 pm. After that, some clean energy is wasted. |
| **4 – 5 pm** | Sun is getting weaker. The battery starts helping. |
| **6 pm – 9 pm** | **Sunset + evening peak.** Homes need 45 kW. Not enough power → **Factory is cut** (load shedding). Battery drains 60 kW every hour; diesel helps. |
| **9 – 11 pm** | **Battery is empty.** Only wind + diesel are left, so one building is still cut each hour (the factory at 9 pm, the homes at 10 pm, the factory again at 11 pm). |
| **Midnight – 5 am** | Demand is low (everyone sleeping). Wind + diesel are enough, so everyone has power, **but it's costly** (~₹1,100 per hour) and polluting. |
| **6 – 7 am** | Factory shift starts (60 kW) before the sun is strong → factory cut again. |
| **8 am** | Sun is back. The cycle repeats. |

**Change the weather to Stormy at night:** the wind turbine jumps to about 38 kW, so much less
diesel is needed. **Cloudy day:** solar gives only 35%, so the battery doesn't fill up and the evening is worse.

---

## Part 8: How the code is organised

All the "thinking" is in Java. Here is every file, in simple words.

```
src/microgrid/
│
├── Main.java ......................... Starts everything (the "power ON button")
│
├── core/  (basic building blocks)
│   ├── Weather.java .................. The 3 weathers and how they affect sun and wind
│   ├── Priority.java ................. The 4 importance levels (Critical, High, Medium, Low)
│   ├── Switchable.java ............... A "promise": things that can be turned ON/OFF
│   └── Json.java ..................... Helper that packs data to send to the website
│
├── sources/  (things that GIVE power)
│   ├── PowerSource.java .............. The common PARENT of all sources (abstract)
│   ├── SolarPanel.java ............... Child: power depends on the sun
│   ├── WindTurbine.java .............. Child: power depends on the wind
│   ├── Battery.java .................. Child: stores and gives back power
│   └── DieselGenerator.java .......... Child: costly backup, can start/stop
│
├── loads/  (things that USE power)
│   ├── Load.java ..................... The common PARENT of all buildings (abstract)
│   ├── Hospital.java ................. Child: 30 kW always, Critical
│   ├── School.java ................... Child: high in school hours, High
│   ├── Home.java ..................... Child: peaks in the evening, Medium
│   └── Factory.java .................. Child: big during the shift, Low
│
├── grid/  (the brain)
│   ├── Microgrid.java ................ Runs the 4 steps every hour
│   ├── LoadBalancer.java ............. Decides who gets power (Step 2)
│   ├── Decision.java ................. Record: one building's Step 2 result (powered / cut / off)
│   ├── Dispatch.java ................. Record: one source's Step 3 result (kW taken, cost)
│   └── HourReport.java ............... A "receipt" of what happened in one hour
│
└── web/
    └── WebServer.java ................ The small website server, built into Java

web/  (the screen: only SHOWS what Java decided)
├── index.html ........................ Page layout
├── style.css ......................... Colours, fonts, look
└── app.js ............................ Draws the diagram and charts, sends button clicks to Java
```

### What each important class does

**`PowerSource` (parent of all sources)**
- Holds what *every* source has: a **name**, **max capacity**, **cost per unit**, and how much it gave this hour.
- Says every child **must** answer: `getAvailablePower(hour, weather)`, `getType()`, `isRenewable()`.
- Has `deliver(kw)`: "give this much power now". Children can add their own behaviour to it.

**`SolarPanel`, `WindTurbine`, `Battery`, `DieselGenerator` (children)**
- Each one writes its **own formula** for `getAvailablePower()` (explained in Part 4).
- `Battery` adds `charge()` to store energy and changes `deliver()` so it **drains** itself.
- `DieselGenerator` changes `deliver()` so it **starts** when asked to give power and **stops** otherwise.

**`Load` (parent of all buildings)**
- Holds the **name**, whether it is **connected** (the operator's switch), and whether it is **powered** this hour.
- Says every child **must** answer: `getDemand(hour)`, `getPriority()`, `getType()`.

**`Hospital`, `School`, `Home`, `Factory` (children)**
- Each one writes its own `getDemand()` (when and how much power) and `getPriority()`.

**`LoadBalancer`**
- Does **Step 2**: sorts buildings by priority and gives power until it runs out. It writes a message for every building it cuts.

**`Microgrid` (the brain)**
- **Has** the list of sources, the list of buildings and a LoadBalancer.
- `nextHour()` moves the clock and runs the **4 steps** (the method is `simulateHour()`).
- `setWeather()` and `toggleLoad()` let the user change things, and then it re-calculates.
- `reset()` builds the village again and starts a new day at 8 am.

**`Decision` and `Dispatch` (records)**
- Small **records** (a Java feature: a tiny class that only carries data and can't be changed).
- `Decision` remembers what Step 2 did for one building: "Textile Factory, needs 60, only 40 left, CUT".
- `Dispatch` remembers what Step 3 took from one source: "Diesel, 10 kW, ₹247".
- The website's **"What the controller decided"** panel shows these lines, so you can see exactly *why* each thing happened.

**`HourReport`**
- A **receipt** for one hour: demand, supply, cost, CO₂, battery %, the list of messages, and the Decision and Dispatch lines.
- Once created, it can **never be changed** (all its values are `final`). History should not change.

**`WebServer`**
- A small website server made **only with Java's own library** (no outside tools).
- Sends the web page files to the browser.
- Answers button clicks by calling the right Java method and sending back the new data.

---

## Part 9: The OOP concepts, where they are and why

OOP means we build the program out of **objects**, just like the real world is made of things.
Our real world has sources and buildings, so our code has `PowerSource` and `Load` objects.

### 1. Class and Object
- A **class** is a **blueprint**. An **object** is a **real thing made from it**.
- `SolarPanel` is the class. `new SolarPanel("Rooftop Solar Farm", 200)` is the object.
- *Like:* a house plan (class) vs. the actual house built from it (object).

### 2. Abstraction: showing only what matters
- `PowerSource` and `Load` are **abstract classes**. You **can't** create them directly.
- They only say **what** must be done (`getAvailablePower()`), not **how**.
- **Why?** "A power source" alone is just an idea. Only a *real* one (solar, wind…) can actually make power.
- *Like:* you can't buy "a vehicle". You buy a car or a bike.

```java
public abstract class PowerSource {
    public abstract double getAvailablePower(int hour, Weather weather); // no body: children decide
}
```

### 3. Inheritance: child gets the parent's things
- `SolarPanel extends PowerSource` means **"a SolarPanel IS A PowerSource"**.
- The child automatically gets the parent's name, capacity, cost and methods. **No repeated code.**
- Same for `Hospital extends Load`, etc.
- *Like:* you inherit your surname from your parents without writing it again.

```java
public class SolarPanel extends PowerSource { ... }
public class Hospital  extends Load        { ... }
```

### 4. Polymorphism: same question, different answers
- The brain asks **every** source the **same question**: `getAvailablePower()`.
  Solar answers using the sun, wind using the weather, the battery using its charge, diesel always says 50.
- The brain **doesn't care which type it's talking to**. It just asks, and the right answer comes back.
- Same with buildings: `getDemand()` gives a different answer for each building.
- **Why it's powerful:** to add a new source (say, a hydro plant), we just make a new child class.
  The brain's code doesn't change at all.
- *Like:* a teacher says "introduce yourself" and each student gives a different answer.

```java
for (PowerSource s : sources) {
    total += s.getAvailablePower(hour, weather);   // each one answers in its own way
}
```

### 5. Encapsulation: protecting your own data
- The battery's stored energy `chargeKwh` is **private**. No other class can touch it directly.
- It can only change through `charge()` and `deliver()`, which **check the rules**:
  never below 0%, never above 100%, never faster than 60 kW.
- **Why?** So nobody can accidentally break the battery (for example, set it to 500% or −20%).
- *Like:* your bank balance. You can't type a new number. You must deposit or withdraw, and the bank checks.

```java
private double chargeKwh;              // hidden: nobody outside can change it
public double charge(double kw) { ... } // the only safe way in, with checks
```

### 6. Interface: a promise
- `Switchable` is an **interface** with 3 methods: `turnOn()`, `turnOff()`, `isOn()`.
- **Buildings** (via `Load`) and the **DieselGenerator** both promise to follow it, even though they
  are completely different things.
- *Like:* a fan and a TV are different, but both have an ON/OFF switch.

### 7. Method overriding
- A child **replaces or extends** a parent's method with its own version (marked `@Override`).
- Example: `Battery.deliver()` first calls the parent's `deliver()` (using `super`), and **then** drains the battery.
- Example: `DieselGenerator.getCo2PerKwh()` returns 0.8. Every other source keeps the parent's default of 0.

### 8. Composition: "HAS A"
- `Microgrid` **has** sources, **has** buildings and **has** a LoadBalancer.
- Inheritance means "IS A". Composition means "HAS A".
- *Like:* a car **has** an engine; a car **is a** vehicle.

### 9. Enum
- `Weather` (Sunny, Cloudy, Stormy) and `Priority` (Critical, High, Medium, Low) are **enums**:
  a fixed list of allowed values. You can't make a "Foggy" weather by mistake; the program refuses it.

### Quick table

| Concept | Where in our project |
|---|---|
| Class & Object | Every `.java` file / every `new ...()` in `Microgrid.reset()` |
| Abstraction | `PowerSource`, `Load` (abstract classes) |
| Inheritance | Solar/Wind/Battery/Diesel → PowerSource; Hospital/School/Home/Factory → Load |
| Polymorphism | `getAvailablePower()`, `getDemand()`, `getPriority()` |
| Encapsulation | `Battery.chargeKwh` (private), all `private` fields + getters |
| Interface | `Switchable` (Load + DieselGenerator) |
| Overriding | `deliver()` in Battery & Diesel, `getCo2PerKwh()` in Diesel |
| Composition | `Microgrid` has sources, loads, LoadBalancer |
| Enum | `Weather`, `Priority` |
| Immutable class | `HourReport` (all `final`) |

---

## Part 10: How the website and Java talk to each other

```
  YOU click "Next hour"
          │
          ▼
  Browser (app.js) sends a request:  /api/next
          │
          ▼
  Java WebServer receives it  ──►  calls  grid.nextHour()
                                         │
                                         ▼
                               Microgrid runs the 4 steps
                                         │
                                         ▼
  Java sends back the result as JSON text (numbers and names)
          │
          ▼
  Browser redraws the diagram, numbers, chart and log
```

**JSON** is just a simple text format for sending data, for example:
`{"hour": 19, "demand": 138, "supplied": 78, ...}`

The website is like a **TV screen**. It only shows things. **All decisions happen in Java.**

### What each button does

| On the screen | Request sent | Java method called |
|---|---|---|
| Page opens | `/api/state` | (just sends the current state) |
| **Next hour** | `/api/next` | `grid.nextHour()` |
| **Auto-play** | `/api/next` every ~1.3 seconds | `grid.nextHour()` again and again |
| **Weather** button | `/api/weather?value=STORMY` | `grid.setWeather(...)` |
| Click a **building** / switch | `/api/toggle?name=Textile Factory` | `grid.toggleLoad(...)` |
| **Reset day** | `/api/reset` | `grid.reset()` |

---

## Part 11: What you see on the screen

| Part of the screen | What it means |
|---|---|
| **Clock (top)** | The simulated time; the bar shows how far through the day we are |
| **Live power flow** | Sources (left) → Grid Controller (middle) → Buildings (right). Moving dots = electricity. Thicker and faster = more power. Red ✕ = building cut. |
| **Middle ring** | Green and full = all demand met. Red and partly filled = shortage. |
| **Sky** | Sun moves in the day; moon and stars at night; clouds in bad weather |
| **6 number tiles** | Demand, Supplied, Clean energy %, Battery %, Cost this hour, CO₂ this hour |
| **Power sources list** | Each source's output, cost and status (charging, running, standby) |
| **Buildings list** | Each building's priority, need, status and on/off switch |
| **24-hour chart** | Red dashed = needed, blue = delivered, green = from solar + wind. Red above blue = someone lost power. |
| **Control room log** | Every decision in plain words ("Textile Factory CUT OFF…") |
| **Guide button** | Help panel and a step-by-step guided tour |

---

## Part 12: Check yourself

You understand the project if you can answer these **without looking**:

1. What is a microgrid?
2. Name the 4 sources and the 4 buildings. Which building is cut first, and which never?
3. What are the 4 steps the program does every hour?
4. Why is diesel used last? (Hint: merit order, cost ₹25, pollution)
5. What happens to extra solar power at noon?
6. Why does the factory get cut at 7 pm? (Walk through Example B.)
7. What is the difference between kW and kWh?
8. Which class is abstract, and why?
9. Show one example each of inheritance, polymorphism and encapsulation in our code.
10. How does the website get data from Java?
11. How would you add a new "Hydro Plant" source? *(Answer: make `HydroPlant extends PowerSource`,
    write its `getAvailablePower()`, add one line in `Microgrid.reset()`. Nothing else changes.)*

If the whole team can answer all 11, you're ready. ✅
