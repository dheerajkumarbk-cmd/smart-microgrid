# Smart Microgrid: terminal edition (OOP only)

Pure Java, no database, no web, no libraries. You type menu numbers; the program simulates the village grid hour by hour.

## Run

Needs Java 17 or newer. In a terminal opened in this folder:

```
.\run.bat
```

## Menu

| Key | Does |
|---|---|
| 1 | Show status (sources and buildings) |
| 2 | Next hour |
| 3 | Run several hours (shows a small table) |
| 4 | Change weather (Sunny / Cloudy / Stormy) |
| 5 | Show this hour's 4 decision steps |
| 6 | Switch a building on/off |
| 7 | Add a building (type, name, kW) |
| 8 | Remove a building |
| 9 | New day at 08:00 |
| 0 | Exit |

## Where each OOP idea is (26 classes)

| Idea | File |
|---|---|
| Abstract class | `sources/PowerSource.java`, `loads/Load.java` |
| Inheritance | `SolarPanel`, `WindTurbine`, `Battery`, `DieselGenerator` extend `PowerSource`; 7 building types extend `Load` |
| Polymorphism (overriding) | `getAvailablePower()` in each source, `getDemand()` in each building; called in one loop in `grid/Microgrid.java` |
| Encapsulation | `sources/Battery.java`: `private chargeKwh`, changed only by `charge()` / `deliver()` |
| Interface | `core/Switchable.java`, implemented by `Load` and `DieselGenerator` |
| Enum | `core/Weather.java`, `core/Priority.java` (enum order = cut order) |
| Record | `grid/Decision.java`, `grid/HourReport.java` |
| Factory pattern | `loads/LoadFactory.java` |
| Observer pattern | `grid/GridListener.java` + `app/AlertPrinter.java` |
| Composition | `Microgrid` has sources, buildings and a `LoadBalancer` |
| Custom exception | `grid/BuildingNotFoundException.java` |
| Exception handling | `app/Console.java` (bad input never crashes the program) |
