> **Note:** this file explains the OOP core from version 1 (sources, loads, the hourly controller), which is still the heart of the project.
> For the full current version (database, login, map, AI, simulation lab, chatbot) and the presentation scripts per teacher, see [docs/scripts/00-START-HERE.md](docs/scripts/00-START-HERE.md).

# Team Guide: Smart Microgrid Power Manager

## 1. The project in 30 seconds (everyone should be able to say this)

> "A microgrid is a small, local power network, like one for a village or a campus.
> Ours has **4 power sources** (solar, wind, battery, diesel) and **4 buildings**
> (hospital, school, homes, factory). Every hour our Java program checks how much
> power is available, gives it to the most important buildings first, uses the
> cheapest and cleanest sources first, and stores extra solar power in the battery
> for the night. When there isn't enough power, the factory is cut first and the
> hospital is never cut."

### Key words to know
| Word | Meaning in simple words |
|---|---|
| **Microgrid** | A small power network that can run on its own |
| **kW** | How much power something gives or uses *right now* |
| **kWh** | How much energy is stored or used *over time* (battery size) |
| **Load** | Anything that uses electricity (a building) |
| **Load shedding** | Cutting power to some buildings when supply is short |
| **Merit order** | Using the cheapest power source first, the costliest last |
| **Renewable** | Clean energy that never runs out (sun, wind) |
| **Curtailment** | Clean energy wasted because the battery is already full |

---

## 2. Who explains what (4 members)

### 👤 Member 1: Abstraction & Inheritance (Power Sources)
**Files:** `sources/PowerSource.java`, `SolarPanel.java`, `WindTurbine.java`

- `PowerSource` is an **abstract class**, so you can't create a plain "power source".
  It only defines *what* every source must do: `getAvailablePower()`, `getType()`, `isRenewable()`.
- `SolarPanel` and `WindTurbine` **extend** it (**inheritance**: "Solar IS A PowerSource").
  They get `name`, `capacity` and `cost` from the parent for free.
- **Say this:** "Solar gives 0 at night and the most at noon. We use a sine curve for the
  sun's height and multiply it by the weather. Wind works day and night, more in a storm."

### 👤 Member 2: Encapsulation (Battery)
**File:** `sources/Battery.java`

- `chargeKwh` is **private**. No other class can write `battery.chargeKwh = 500`.
- It changes only through `charge()` and `deliver()`, which **guarantee** the level
  stays between 0% and 100% and that it never charges faster than its max rate.
- `deliver()` **overrides** the parent method: it calls `super.deliver()` and *then* drains the battery.
- **Say this:** "Encapsulation means the object protects its own data. The battery
  decides how much it accepts. Nobody can break its rules from outside."

### 👤 Member 3: Polymorphism & Interface (Buildings + Diesel)
**Files:** `loads/Load.java`, `Hospital.java`, `School.java`, `Home.java`, `Factory.java`,
`core/Switchable.java`, `sources/DieselGenerator.java`

- The `LoadBalancer` calls `load.getDemand(hour)` on every building **without knowing
  which type it is**. Each one answers differently:
  Hospital is always 30 kW, School is high only in school hours, Homes peak in the evening,
  and the Factory runs a day shift. **Same method, different behaviour = polymorphism.**
- `getPriority()` is also polymorphic: Hospital is CRITICAL and Factory is LOW.
- `Switchable` is an **interface**. Two unrelated things, a building and a diesel engine,
  both promise `turnOn()`, `turnOff()` and `isOn()`.
- `DieselGenerator` **overrides** `getCo2PerKwh()` (0.8 kg, while all others default to 0).

### 👤 Member 4: Composition & the System (Grid + Website)
**Files:** `grid/Microgrid.java`, `grid/LoadBalancer.java`, `grid/HourReport.java`, `web/WebServer.java`

- **Composition:** a `Microgrid` *HAS* a list of sources, a list of loads and a LoadBalancer.
- The **4 steps every hour** (in `simulateHour()`):
  1. Ask every source how much it can give
  2. `LoadBalancer` sorts buildings by priority and powers them until power runs out
  3. Take that power from the cheapest sources first (merit order)
  4. Put leftover solar/wind into the battery
- `HourReport` is **immutable** (all fields `final`): once an hour is recorded, it can't change.
- `WebServer` uses Java's built-in `HttpServer`. The web page asks `/api/next` and Java
  replies with JSON. **All the logic is in Java; the page only displays it.**

---

## 3. Live demo script (about 3 minutes)

1. **08:00, Sunny:** "Everything is powered and most of it comes from solar. Diesel is on standby."
2. Click **Next hour** a few times up to **13:00–14:00**. "The battery is filling with extra solar.
   Once it's at 100% you'll see 'clean energy wasted'. That's called curtailment."
3. Click **Auto-play** and let it reach **18:00**. "The sun has set and the evening demand
   peaks. There isn't enough power, so the **Factory is cut first** because it has the
   lowest priority. The hospital stays on."
4. Point at the **chart**: the red dashed demand line goes above the blue supplied line,
   and that gap is the shortage.
5. Switch the **Weather to Stormy**: "Strong wind, so the turbine now gives much more."
6. **Disconnect the Factory** using the switch: "Now the homes have enough power."
7. Point to the **cost and CO₂** tiles when the diesel runs: "Diesel is costly and polluting,
   so it is used last."

---

## 4. Likely viva questions

**Q: Why is `PowerSource` abstract and not a normal class?**
A: A "power source" by itself is just an idea. Only real ones (solar, wind…) can produce
power, so we stop anyone creating a plain one.

**Q: Abstract class vs interface, and where do you use each?**
A: An abstract class shares code and fields (`PowerSource` gives name, capacity and cost to
all children). An interface is only a promise of methods (`Switchable`), and unrelated
classes can share it: a building and a diesel engine.

**Q: Where is method overriding?**
A: `getAvailablePower()` in each source, `deliver()` in Battery and Diesel, `getCo2PerKwh()` in Diesel,
and `getDemand()`/`getPriority()` in each building.

**Q: How do you add a new source, like hydro power?**
A: Create `HydroPlant extends PowerSource`, write its `getAvailablePower()`, and add one line
in `Microgrid.reset()`. Nothing else changes. That's the benefit of OOP (open for extension).

**Q: Why does the hospital never get cut?**
A: It has `Priority.CRITICAL`, and the LoadBalancer sorts buildings by priority, so it is always served first.

**Q: Why is the battery used before the diesel?**
A: Merit order: sources are sorted by `costPerKwh`. Solar and wind cost ₹0, battery wear ₹1 and diesel ₹25.

**Q: What does `synchronized` do in Microgrid?**
A: The web server can handle two requests at once. `synchronized` makes them wait in turn,
so the grid's data is never changed by two requests at the same time.

**Q: Which libraries did you use?**
A: None. Only the standard Java library, including the built-in `com.sun.net.httpserver` for the website.
