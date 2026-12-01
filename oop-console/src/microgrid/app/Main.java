package microgrid.app;

import java.util.List;

import microgrid.core.Weather;
import microgrid.grid.BuildingNotFoundException;
import microgrid.grid.Decision;
import microgrid.grid.HourReport;
import microgrid.grid.Microgrid;
import microgrid.loads.Load;
import microgrid.loads.LoadFactory;
import microgrid.sources.Battery;
import microgrid.sources.DieselGenerator;
import microgrid.sources.PowerSource;

/**
 * Smart Microgrid Power Manager - TERMINAL version (OOP only, no database, no web).
 * The user types menu numbers; the Microgrid object does the work.
 */
public class Main {

    private final Microgrid grid = new Microgrid();
    private final Console console = new Console();

    public static void main(String[] args) {
        new Main().run();
    }

    private void run() {
        grid.addListener(new AlertPrinter());   // OBSERVER: prints alerts after every hour
        banner();
        showStatus();
        try {
            while (true) {
                menu();
                int choice = console.number("Choose an option: ", 0, 9);
                System.out.println();
                switch (choice) {
                    case 1 -> showStatus();
                    case 2 -> nextHour();
                    case 3 -> runHours();
                    case 4 -> changeWeather();
                    case 5 -> showDecisions();
                    case 6 -> toggleBuilding();
                    case 7 -> addBuilding();
                    case 8 -> removeBuilding();
                    case 9 -> { grid.reset(); System.out.println("New day started at 08:00."); showStatus(); }
                    case 0 -> { System.out.println("Goodbye!"); return; }
                    default -> { }
                }
            }
        } catch (Console.InputClosed end) {
            System.out.println("\nInput closed. Goodbye!");
        }
    }

    // ------------------------------------------------------------------ menu actions

    private void nextHour() {
        HourReport r = grid.nextHour();
        System.out.println("Clock moved to " + Console.hh(r.hour()) + ".");
        showStatus();
    }

    private void runHours() {
        int n = console.number("How many hours to run (1-24)? ", 1, 24);
        System.out.println("  Hour   Demand  Supplied  Battery  Cut");
        for (int i = 0; i < n; i++) {
            HourReport r = grid.nextHour();
            long cut = r.decisions().stream().filter(d -> d.result().equals("CUT")).count();
            System.out.printf("  %s  %6.1f  %8.1f  %6.0f%%  %s%n", Console.hh(r.hour()), r.demandKw(),
                    r.suppliedKw(), r.batteryPercent(), cut == 0 ? "-" : cut + " building(s)");
        }
        System.out.println();
        showStatus();
    }

    private void changeWeather() {
        Weather[] all = Weather.values();
        for (int i = 0; i < all.length; i++) System.out.println("  " + (i + 1) + ". " + all[i].getLabel());
        int w = console.number("Weather (1-" + all.length + "): ", 1, all.length);
        grid.setWeather(all[w - 1]);
        System.out.println("Weather is now " + all[w - 1].getLabel() + ".");
        showStatus();
    }

    private void toggleBuilding() {
        listBuildings();
        int id = console.number("Building number to switch on/off: ", 1, 999);
        try {
            Load b = grid.toggleBuilding(id);
            System.out.println(b.getName() + " is now " + (b.isOn() ? "CONNECTED" : "DISCONNECTED") + ".");
            showStatus();
        } catch (BuildingNotFoundException ex) {
            System.out.println("  " + ex.getMessage());
        }
    }

    private void addBuilding() {
        List<String> types = LoadFactory.TYPES;
        for (int i = 0; i < types.size(); i++) System.out.println("  " + (i + 1) + ". " + types.get(i));
        int t = console.number("Type (1-" + types.size() + "): ", 1, types.size());
        String name = "";
        while (name.isEmpty()) name = console.text("Name: ");
        double kw = console.decimal("Rated power in kW (1-500): ", 1, 500);
        Load b = grid.addBuilding(LoadFactory.create(types.get(t - 1), grid.nextBuildingId(), name, kw));  // FACTORY
        System.out.printf("Added %s (%s, %s priority, %.0f kW) as building %d.%n",
                b.getName(), b.getType(), b.getPriority().getLabel(), b.getRatedKw(), b.getId());
        showStatus();
    }

    private void removeBuilding() {
        listBuildings();
        int id = console.number("Building number to remove: ", 1, 999);
        try {
            Load b = grid.removeBuilding(id);
            System.out.println(b.getName() + " removed.");
        } catch (BuildingNotFoundException ex) {
            System.out.println("  " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------------ screens

    private void showStatus() {
        HourReport r = grid.getCurrentReport();
        line();
        System.out.printf(" %s   Weather: %s   Demand %.1f kW   Supplied %.1f kW   Clean %.0f%%%n",
                Console.hh(grid.getHour()), grid.getWeather().getLabel(), r.demandKw(), r.suppliedKw(), r.renewablePercent());
        line();
        System.out.println(" SOURCES                      Can give   Giving   Note");
        for (PowerSource s : grid.getSources()) {             // POLYMORPHISM: one loop, four kinds of source
            String note = s.isRenewable() ? "renewable" : "";
            if (s instanceof Battery b) note = String.format("%.0f%% of %.0f kWh", b.getChargePercent(), b.getStorageKwh());
            if (s instanceof DieselGenerator d) note = d.isOn() ? "RUNNING" : "stopped";
            System.out.printf(" %-26s %7.1f kW %6.1f kW  %s%n", s.getName(),
                    s.getAvailablePower(grid.getHour(), grid.getWeather()), s.getOutputKw(), note);
        }
        System.out.println();
        listBuildings();
        System.out.printf(" Cost this hour: Rs %.0f   CO2: %.1f kg%n", r.costRs(), r.co2Kg());
        for (String e : r.events()) System.out.println("  * " + e);
        line();
    }

    private void listBuildings() {
        System.out.println(" #  BUILDING                 TYPE          PRIORITY   NEEDS     STATUS");
        int hour = grid.getHour();
        for (Load b : grid.getLoads()) {
            String status = !b.isOn() ? "switched off" : b.isPowered() ? "POWERED" : "CUT (load shedding)";
            System.out.printf(" %-2d %-24s %-13s %-9s %6.1f kW  %s%n", b.getId(), b.getName(), b.getType(),
                    b.getPriority().getLabel(), b.getDemand(hour), status);
        }
    }

    /** The 4 steps of this hour, as the controller decided them. */
    private void showDecisions() {
        HourReport r = grid.getCurrentReport();
        System.out.println("STEP 1 - Measure: " + String.format("%.1f kW available", r.availableKw()));
        System.out.println("STEP 2 - Priority order (Critical first):");
        for (Decision d : r.decisions()) {
            System.out.printf("   %-24s %-9s needs %5.1f kW, %6.1f kW left -> %s%n",
                    d.building(), d.priority(), d.needKw(), d.leftBeforeKw(), d.result());
        }
        System.out.println("STEP 3 - Merit order (cheapest source first):");
        for (String d : r.dispatches()) System.out.println("   " + d);
        System.out.printf("STEP 4 - Store: %.1f kW into the battery, %.1f kW wasted. Battery now %.0f%%.%n",
                r.storedKw(), r.wastedKw(), r.batteryPercent());
    }

    private void menu() {
        System.out.println();
        System.out.println(" 1 Show status        2 Next hour         3 Run several hours");
        System.out.println(" 4 Change weather     5 Show decisions    6 Switch building on/off");
        System.out.println(" 7 Add building       8 Remove building   9 New day      0 Exit");
    }

    private static void banner() {
        System.out.println("==========================================================");
        System.out.println("   SMART MICROGRID POWER MANAGER  -  terminal edition");
        System.out.println("   Solar, wind, battery and diesel for a village grid.");
        System.out.println("   Hospital first, factory last; cheapest source first.");
        System.out.println("==========================================================");
    }

    private static void line() {
        System.out.println("----------------------------------------------------------------------------");
    }
}
