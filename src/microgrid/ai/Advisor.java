package microgrid.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import microgrid.live.Prices;
import microgrid.loads.Load;
import microgrid.notify.Notifier.Level;

/**
 * A RULE ENGINE on top of the forecast: simple "if this, then say that" rules
 * written by a human expert. The machine-learning part predicts the numbers;
 * these rules turn the numbers into clear advice.
 *
 * Rules:
 *   1. Shortage ahead      -> when, how much, which buildings would be cut first
 *   2. Charge the battery  -> if a fuller battery would cover the shortage
 *   3. Load shifting       -> move flexible loads (factory, water pump) to sunny surplus hours
 *   4. Diesel cost         -> expected fuel cost in Rupees
 *   5. Wasted clean energy -> run flexible loads when there is surplus
 *   6. Battery low         -> level falls below 20%
 *   If nothing fires, say the grid looks healthy.
 */
final class Advisor {

    private static final double LOW_BATTERY_PCT = 20;
    private static final double MIN_KW = 0.5;          // ignore tiny amounts
    private static final Set<String> FLEXIBLE_TYPES = Set.of("Factory", "WaterPump");

    List<Advice> advise(Forecast forecast, GridSnapshot grid, Prices prices) {
        List<ForecastPoint> points = forecast.points();
        List<Advice> items = new ArrayList<>();
        shortage(points, grid, forecast.fromHour(), items);
        diesel(points, prices, items);
        curtailment(points, grid, items);
        batteryLow(points, items);
        if (items.isEmpty()) items.add(healthy(points));

        // most serious first, then the soonest
        items.sort(Comparator.comparing((Advice a) -> a.severity()).reversed()
                .thenComparingInt(a -> hoursAhead(forecast.fromHour(), a.atHour())));
        return items;
    }

    // ----- rule 1, 2 and 3: shortage -----

    private void shortage(List<ForecastPoint> points, GridSnapshot grid, int fromHour, List<Advice> items) {
        List<ForecastPoint> shortHours = points.stream().filter(p -> p.shortage() > 0).toList();
        if (shortHours.isEmpty()) return;
        ForecastPoint first = shortHours.get(0);
        ForecastPoint worst = shortHours.stream().max(Comparator.comparingDouble(ForecastPoint::shortage)).orElseThrow();
        Level level = hoursAhead(fromHour, first.hour()) <= AnomalyDetector.ALERT_WITHIN_HOURS
                ? Level.CRITICAL : Level.WARN;

        items.add(new Advice(level, "Shortage expected at " + clock(first.hour()), String.format(Locale.US,
                "Forecast demand %.0f kW vs %.0f kW available at %s (short by %.0f kW). "
                        + "%d of the next %d hours are short; the worst is %s, short by %.0f kW. "
                        + "Likely cut first (lowest priority first): %s.",
                first.demand(), first.capacity(), clock(first.hour()), first.shortage(),
                shortHours.size(), points.size(), clock(worst.hour()), worst.shortage(),
                String.join(", ", likelyCuts(grid, first))), first.hour()));

        chargeBattery(points, shortHours, grid, items);
        shiftLoads(points, shortHours, grid, items);
    }

    /** Rule 2: only useful if, in a short hour, the battery is limited by its stored energy (not its rate). */
    private void chargeBattery(List<ForecastPoint> points, List<ForecastPoint> shortHours,
                               GridSnapshot grid, List<Advice> items) {
        double missingKwh = 0;
        for (ForecastPoint p : shortHours) {
            double unusedRate = grid.batteryRateKw() - p.batteryKw(); // battery could give this much more
            missingKwh += Math.min(p.shortage(), Math.max(0, unusedRate));
        }
        if (missingKwh < MIN_KW || grid.batteryStorageKwh() <= 0) return;

        ForecastPoint first = shortHours.get(0);
        int index = points.indexOf(first);
        double levelBefore = index == 0
                ? grid.batteryStoredKwh() / grid.batteryStorageKwh() * 100
                : points.get(index - 1).batteryPercent();
        double target = Math.min(100, levelBefore + missingKwh / grid.batteryStorageKwh() * 100);
        int byHour = (first.hour() + 23) % 24;
        items.add(new Advice(Level.WARN, "Charge the battery before " + clock(first.hour()), String.format(Locale.US,
                "The battery will run low during the shortage. About %.0f kWh more stored energy would cover it: "
                        + "keep the battery above %.0f%% by %s (it is heading for %.0f%%) by saving power in the hours before.",
                missingKwh, target, clock(byHour), levelBefore), byHour));
    }

    /** Rule 3: LOAD SHIFTING - run flexible loads when clean energy is spare, not during the shortage. */
    private void shiftLoads(List<ForecastPoint> points, List<ForecastPoint> shortHours,
                            GridSnapshot grid, List<Advice> items) {
        ForecastPoint first = shortHours.get(0);
        List<Load> flexible = flexibleLoads(grid, first.hour());
        if (flexible.isEmpty()) return;
        Load biggest = flexible.get(0);
        double kw = biggest.getDemand(first.hour());

        List<ForecastPoint> spare = points.stream()
                .filter(p -> p.renewable() - p.demand() > MIN_KW).toList();
        if (spare.isEmpty()) {
            items.add(new Advice(Level.INFO, "Pause the " + biggest.getName() + " during the shortage",
                    String.format(Locale.US, "No spare solar or wind is forecast in the next %d hours. "
                            + "Pausing the %s (%.0f kW, flexible) from %s closes a %.0f kW gap "
                            + "so higher-priority buildings stay powered.",
                            points.size(), biggest.getName(), kw, clock(first.hour()), first.shortage()),
                    first.hour()));
            return;
        }
        double spareKw = spare.stream().mapToDouble(p -> p.renewable() - p.demand()).max().orElse(0);
        items.add(new Advice(Level.INFO, "Shift the " + biggest.getName() + " to " + range(spare),
                String.format(Locale.US, "Load shifting: at %s the %s needs %.0f kW while the grid is %.0f kW short. "
                        + "During %s there is up to %.0f kW of spare clean energy. Running the shift then avoids "
                        + "the cut and saves diesel.",
                        clock(first.hour()), biggest.getName(), kw, first.shortage(), range(spare), spareKw),
                spare.get(0).hour()));
    }

    // ----- rule 4: diesel cost -----

    private void diesel(List<ForecastPoint> points, Prices prices, List<Advice> items) {
        List<ForecastPoint> running = points.stream().filter(p -> p.dieselKw() > MIN_KW).toList();
        if (running.isEmpty()) return;
        double kwh = running.stream().mapToDouble(ForecastPoint::dieselKw).sum(); // each point is 1 hour
        double rupees = kwh * prices.dieselRsPerKwh();
        items.add(new Advice(Level.INFO, String.format(Locale.US, "Diesel needed: about Rs %,.0f", rupees),
                String.format(Locale.US, "The generator is expected to run %d hour(s) during %s and make %.0f kWh. "
                        + "At Rs %.2f per litre and %.1f kWh per litre that is Rs %.2f per kWh, about Rs %,.0f of fuel.",
                        running.size(), range(running), kwh, prices.dieselRsPerLitre(), prices.kwhPerLitre(),
                        prices.dieselRsPerKwh(), rupees), running.get(0).hour()));
    }

    // ----- rule 5: wasted clean energy -----

    private void curtailment(List<ForecastPoint> points, GridSnapshot grid, List<Advice> items) {
        List<ForecastPoint> wasted = points.stream().filter(p -> p.curtailedKw() > MIN_KW).toList();
        if (wasted.isEmpty()) return;
        double kwh = wasted.stream().mapToDouble(ForecastPoint::curtailedKw).sum();
        List<String> names = flexibleLoads(grid, wasted.get(0).hour()).stream().map(Load::getName).toList();
        String suggestion = names.isEmpty()
                ? "Good time for flexible jobs such as water pumping or machine work."
                : "Run flexible loads such as the " + String.join(" and the ", names) + " then.";
        items.add(new Advice(Level.INFO, "Clean energy will be wasted around " + clock(wasted.get(0).hour()),
                String.format(Locale.US, "About %.0f kWh of solar and wind cannot be used or stored during %s "
                        + "(battery full or at its charging limit). %s", kwh, range(wasted), suggestion),
                wasted.get(0).hour()));
    }

    // ----- rule 6: battery low -----

    private void batteryLow(List<ForecastPoint> points, List<Advice> items) {
        ForecastPoint lowest = points.stream().min(Comparator.comparingDouble(ForecastPoint::batteryPercent)).orElseThrow();
        if (lowest.batteryPercent() >= LOW_BATTERY_PCT) return;
        ForecastPoint firstLow = points.stream().filter(p -> p.batteryPercent() < LOW_BATTERY_PCT).findFirst().orElseThrow();
        items.add(new Advice(Level.WARN, "Battery low by " + clock(firstLow.hour()), String.format(Locale.US,
                "The battery is forecast to be below %.0f%% from %s, lowest %.0f%% at %s. "
                        + "Until the sun recharges it, any shortfall must come from diesel or from cutting loads.",
                LOW_BATTERY_PCT, clock(firstLow.hour()), lowest.batteryPercent(), clock(lowest.hour())),
                firstLow.hour()));
    }

    private Advice healthy(List<ForecastPoint> points) {
        ForecastPoint peak = points.stream().max(Comparator.comparingDouble(ForecastPoint::demand)).orElseThrow();
        double minBattery = points.stream().mapToDouble(ForecastPoint::batteryPercent).min().orElse(0);
        return new Advice(Level.INFO, "Grid looks healthy for the next " + points.size() + " hours",
                String.format(Locale.US, "No shortage, diesel or wasted energy forecast. Demand peaks at %.0f kW at %s "
                        + "and the battery stays above %.0f%%.", peak.demand(), clock(peak.hour()), minBattery),
                points.get(0).hour());
    }

    // ----- helpers -----

    /**
     * Which buildings the LoadBalancer would cut at this hour: it serves buildings from
     * Critical to Low priority and cuts any building that no longer fits.
     */
    static List<String> likelyCuts(GridSnapshot grid, ForecastPoint p) {
        List<String> cut = new ArrayList<>();
        double remaining = p.capacity();
        List<Load> byPriority = grid.loads().stream().filter(Load::isOn)
                .sorted(Comparator.comparing(Load::getPriority)).toList();
        for (Load load : byPriority) {
            double need = load.getDemand(p.hour());
            if (need <= remaining) {
                remaining -= need;
            } else {
                cut.add(String.format(Locale.US, "%s (%.0f kW, %s priority)",
                        load.getName(), need, load.getPriority().getLabel()));
            }
        }
        if (cut.isEmpty()) cut.add("no single building; the gap is very small");
        return cut;
    }

    /** Connected flexible loads, biggest demand at that hour first. */
    private static List<Load> flexibleLoads(GridSnapshot grid, int hour) {
        return grid.loads().stream()
                .filter(l -> l.isOn() && FLEXIBLE_TYPES.contains(l.getType()) && l.getDemand(hour) > MIN_KW)
                .sorted(Comparator.comparingDouble((Load l) -> l.getDemand(hour)).reversed())
                .toList();
    }

    static String clock(int hour) {
        return String.format(Locale.US, "%02d:00", hour);
    }

    private static String range(List<ForecastPoint> points) {
        int from = points.get(0).hour();
        int to = points.get(points.size() - 1).hour();
        return from == to ? clock(from) : clock(from) + "-" + clock(to);
    }

    private static int hoursAhead(int fromHour, int hour) {
        int ahead = (hour - fromHour + 24) % 24;
        return ahead == 0 ? 24 : ahead;
    }
}
