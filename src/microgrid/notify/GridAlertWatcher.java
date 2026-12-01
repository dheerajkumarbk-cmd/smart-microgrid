package microgrid.notify;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import microgrid.grid.Decision;
import microgrid.grid.Dispatch;
import microgrid.grid.HourReport;

/**
 * OBSERVER: listens to every simulated hour (Microgrid.addHourListener) and raises
 * a notification only when something CHANGES (a "transition"), never every hour:
 *   - load shedding started / changed / ended
 *   - battery dropped below 20% / became full
 *   - diesel generator started / stopped
 * It remembers the previous state in a few fields to detect the change.
 */
public class GridAlertWatcher implements Consumer<HourReport> {

    private static final double BATTERY_LOW_PERCENT = 20;
    private static final double BATTERY_FULL_PERCENT = 99.9;

    private final Notifier notifier;

    private List<String> previouslyCut = List.of();
    private boolean batteryWasLow = false;
    private boolean batteryWasFull = false;
    private boolean dieselWasRunning = false;

    public GridAlertWatcher(Notifier notifier) {
        this.notifier = notifier;
    }

    @Override
    public void accept(HourReport report) {
        checkLoadShedding(report);
        checkBattery(report);
        checkDiesel(report);
    }

    private void checkLoadShedding(HourReport report) {
        List<Decision> cut = new ArrayList<>();
        for (Decision d : report.getDecisions()) {
            if (d.result().equals("CUT")) cut.add(d);
        }
        List<String> cutNames = new ArrayList<>();
        for (Decision d : cut) cutNames.add(d.building());

        String time = clock(report.getHour());
        if (!cutNames.isEmpty() && !cutNames.equals(previouslyCut)) {
            boolean critical = cut.stream().anyMatch(d -> d.priority().equals("Critical"));
            String title = previouslyCut.isEmpty() ? "Load shedding started" : "Load shedding changed";
            notifier.notify(critical ? Notifier.Level.CRITICAL : Notifier.Level.WARN, title,
                    describeCuts(cut, time), report.getHour());
        } else if (cutNames.isEmpty() && !previouslyCut.isEmpty()) {
            notifier.notify(Notifier.Level.INFO, "Load shedding ended",
                    "All connected buildings have power again at " + time + ".", report.getHour());
        }
        previouslyCut = List.copyOf(cutNames);
    }

    private static String describeCuts(List<Decision> cut, String time) {
        List<String> parts = new ArrayList<>();
        for (Decision d : cut) {
            parts.add(String.format("%s cut off at %s - needs %.0f kW, only %.0f kW left",
                    d.building(), time, d.needKw(), d.leftBeforeKw()));
        }
        return String.join("; ", parts) + ".";
    }

    private void checkBattery(HourReport report) {
        double percent = report.getBatteryPercent();
        boolean low = percent < BATTERY_LOW_PERCENT;
        boolean full = percent >= BATTERY_FULL_PERCENT;
        if (low && !batteryWasLow) {
            notifier.notify(Notifier.Level.WARN, "Battery low",
                    String.format("Battery dropped to %.0f%% at %s.", percent, clock(report.getHour())),
                    report.getHour());
        }
        if (full && !batteryWasFull) {
            notifier.notify(Notifier.Level.INFO, "Battery full",
                    "Battery reached 100% at " + clock(report.getHour()) + ". Extra solar power may be wasted.",
                    report.getHour());
        }
        batteryWasLow = low;
        batteryWasFull = full;
    }

    private void checkDiesel(HourReport report) {
        double dieselKw = 0;
        for (Dispatch d : report.getDispatches()) {
            if (d.type().equals("Diesel")) dieselKw += d.kw();
        }
        boolean running = dieselKw > 0;
        if (running && !dieselWasRunning) {
            notifier.notify(Notifier.Level.WARN, "Diesel generator started",
                    String.format("Diesel backup started at %s and is supplying %.0f kW (Rs 25 per kWh).",
                            clock(report.getHour()), dieselKw),
                    report.getHour());
        } else if (!running && dieselWasRunning) {
            notifier.notify(Notifier.Level.INFO, "Diesel generator stopped",
                    "Diesel backup stopped at " + clock(report.getHour()) + ".", report.getHour());
        }
        dieselWasRunning = running;
    }

    private static String clock(int hour) {
        return String.format("%02d:00", hour);
    }
}
