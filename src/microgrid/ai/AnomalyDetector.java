package microgrid.ai;

import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import microgrid.grid.HourReport;
import microgrid.notify.Notifier;

/**
 * Watches every simulated hour and raises notifications.
 *
 * 1. UNUSUAL DEMAND (anomaly detection): compare what was really used with what the
 *    model expected for that hour and weather. If the difference is bigger than
 *    15 kW AND bigger than 20% of the expected value, something odd happened
 *    (a fault, a meter problem, an unplanned machine) -> WARN.
 * 2. SHORTAGE SOON: if the forecast shows a shortage within the next 3 hours -> CRITICAL.
 *    Only once per predicted event, not every hour while it lasts.
 */
final class AnomalyDetector {

    static final int ALERT_WITHIN_HOURS = 3;
    static final double MIN_ERROR_KW = 15;
    static final double MIN_ERROR_SHARE = 0.20;

    private final Notifier notifier;
    private final Set<Integer> alreadyWarnedHours = new HashSet<>(); // shortage hours we have warned about

    AnomalyDetector(Notifier notifier) {
        this.notifier = notifier;
    }

    synchronized void checkDemand(HourReport report, double expectedKw) {
        double actual = report.getDemandKw();
        double error = actual - expectedKw;
        double limit = Math.max(MIN_ERROR_KW, MIN_ERROR_SHARE * expectedKw);
        if (Math.abs(error) <= limit) return;

        notifier.notify(Notifier.Level.WARN, "Unusual demand at " + Advisor.clock(report.getHour()),
                String.format(Locale.US, "Measured %.0f kW but the AI expected about %.0f kW (%s by %.0f kW). "
                                + "Check for a fault or an unplanned load.",
                        actual, expectedKw, error > 0 ? "higher" : "lower", Math.abs(error)),
                report.getHour());
    }

    synchronized void checkShortage(Forecast forecast, GridSnapshot grid) {
        alreadyWarnedHours.remove(forecast.fromHour()); // this hour is now in the past
        Optional<ForecastPoint> soon = forecast.points().stream()
                .limit(ALERT_WITHIN_HOURS).filter(p -> p.shortage() > 0).findFirst();
        if (soon.isEmpty() || alreadyWarnedHours.contains(soon.get().hour())) return;

        // remember every hour of this shortage event so we do not warn again while it lasts
        int index = forecast.points().indexOf(soon.get());
        for (ForecastPoint p : forecast.points().subList(index, forecast.points().size())) {
            if (p.shortage() <= 0) break;
            alreadyWarnedHours.add(p.hour());
        }

        ForecastPoint p = soon.get();
        notifier.notify(Notifier.Level.CRITICAL, "Shortage predicted at " + Advisor.clock(p.hour()),
                String.format(Locale.US, "The AI forecasts %.0f kW of demand but only %.0f kW available at %s "
                                + "(short by %.0f kW). Likely cut: %s.",
                        p.demand(), p.capacity(), Advisor.clock(p.hour()), p.shortage(),
                        String.join(", ", Advisor.likelyCuts(grid, p))),
                p.hour());
    }
}
