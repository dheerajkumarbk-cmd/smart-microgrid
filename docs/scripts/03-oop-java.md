# Script for the OOP / Java teacher

**Goal:** show the four OOP pillars and real design patterns in our own code.

Do the 5-minute demo first ([01-demo-script.md](01-demo-script.md)), then explain this part (about 5–7 minutes).
All files are under `src/microgrid/`. The project is about 140 Java classes, written in plain Java 17+ with no frameworks.

## 1. Abstraction (1 min)
Open `sources/PowerSource.java`.
> "`PowerSource` is an **abstract class**. You cannot create a plain 'power source'. It only says *what*
> every source must do, for example `getAvailablePower(hour, weather)`, and not *how*."

Same idea for buildings: `loads/Load.java` is abstract; `getDemand(hour)` is left to each building type.

## 2. Inheritance (1 min)
| Parent | Children |
|---|---|
| `PowerSource` | `SolarPanel`, `WindTurbine`, `Battery`, `DieselGenerator` |
| `Load` | `Hospital`, `School`, `Home`, `Shop`, `Factory`, `WaterPump`, `StreetLights` |

> "Solar *is a* PowerSource. It gets the name, capacity and cost fields from the parent for free and only adds
> what is special about it: the sun curve."

## 3. Polymorphism (1 min)
Open `grid/Microgrid.java` (or `grid/LoadBalancer.java`).
> "The grid has one `List<PowerSource>` and one `List<Load>`. It calls `source.getAvailablePower(...)` on each
> one without knowing if it is solar or diesel. Java picks the right method at run time. That is **run-time
> polymorphism (method overriding)**. Adding a new source, like a hydro turbine, needs no change in the grid."

Show `loads/Hospital.java`: `getDemand()` returns the full rating all day. `loads/School.java` returns more during class hours.

## 4. Encapsulation (45 s)
Open `sources/Battery.java`.
> "The charge level is `private`. Nobody can set it directly. You can only call `charge()` and `deliver()`,
> which check the limits: the battery cannot go above 100% or below 0%, or charge faster than its rate.
> The object protects its own rules."

## 5. Interfaces (45 s)
- `core/Switchable.java`: things that can be turned on and off. `Load` and `DieselGenerator` implement it,
  even though they have different parents. That is **multiple inheritance of type** through an interface.
- `sim/DispatchController.java`, `sim/Optimizer.java`, `ai/RegressionModel.java`, `assistant/ChatModel.java`,
  `live/WeatherSource.java`, and 7 `db/*Repository.java` interfaces.

## 6. Design patterns (1.5 min)
| Pattern | Where | In one line |
|---|---|---|
| **Strategy** | `sim/DispatchController` → `SmartController`, `BaselineController` | Swap the decision logic; the simulator does not change. That is how we compare smart vs manual. |
| **Strategy** | `sim/Optimizer` → `GeneticAlgorithm`, `SimulatedAnnealing` | Two search algorithms behind one interface. |
| **Factory** | `loads/LoadCreator.create(type, ...)` | Builds the right `Load` subclass from a type name stored in the database. |
| **Repository** | `db/BuildingRepository` → `JdbcBuildingRepository` | Business code never sees SQL. |
| **Observer** | `notify/GridAlertWatcher` listens to every hour report; `Notifier` → `NotificationService` | The grid does not know who listens; alerts are raised by observers. |
| **Adapter** | `assistant/GeminiClient implements ChatModel` | Hides Google's API behind our own interface; another LLM could replace it. |

## 7. Other Java features (30 s)
- **Records** (`SystemDesign`, `GridModel`, `ChatTurn`): immutable data classes.
- **Enums with fields** (`Priority`, `Weather`, `Objective`).
- **Exceptions:** custom `DataAccessException`, `ChatException`, `NotFoundException`.
- **Collections & streams:** sorting buildings by priority with `Comparator`.
- **Concurrency:** Monte Carlo runs in parallel; `ConcurrentHashMap` caches results.
- Built-in `com.sun.net.httpserver.HttpServer`: the web server is plain Java.

## Likely questions
| Question | Answer |
|---|---|
| Abstract class vs interface, why both? | Abstract class when children share code and fields (`PowerSource` has name, capacity, cost). Interface when unrelated classes share only an ability (`Switchable`). |
| Where is overloading? | Constructors of `Battery`/`Load`, and helper methods in `Json` with different parameter types. |
| How do you add a new building type? | Write a new subclass of `Load`, register it in `LoadCreator`, add a row to `building_types`. Nothing else changes (open/closed principle). |
| Why records? | Data that never changes after it is created; Java writes `equals`, `hashCode` and `toString` for us. |
| SOLID? | Single responsibility (one class per job), open/closed (new sources without editing the grid), dependency inversion (code depends on `BuildingRepository`, not on JDBC). |
