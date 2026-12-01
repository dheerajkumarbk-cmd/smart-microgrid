package microgrid.ai;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

import microgrid.core.Weather;
import microgrid.grid.HourReport;

/**
 * Keeps the models up to date and makes the 12-hour forecast.
 *
 * WHEN DOES IT RETRAIN?
 *   - when the buildings or sources change (their "signature" text is different), and
 *   - every 24 simulated hours, so newly observed hours are learned.
 * Training is lazy: it happens the next time a model is needed.
 *
 * Thread-safe: methods are synchronized, and they never call the Microgrid
 * (they work on a GridSnapshot), so they can never deadlock with the grid.
 */
public final class Forecaster {

    public static final int HORIZON = 12;
    private static final int RETRAIN_EVERY_HOURS = 24;
    private static final int MAX_OBSERVED = 24;

    private final ModelTrainer trainer = new ModelTrainer();
    private final Deque<ObservedHour> observed = new ArrayDeque<>();
    private TrainedModels models;
    private String trainedForSignature;
    private int hoursSinceTraining;

    /** @param history the hours the grid has already simulated (used as real observations) */
    public Forecaster(List<HourReport> history, Weather weatherSoFar) {
        for (HourReport r : history) remember(new ObservedHour(r.getHour(), weatherSoFar, r.getDemandKw()));
    }

    /** Called after each simulated hour with what really happened. */
    public synchronized void recordHour(HourReport report, Weather weather) {
        remember(new ObservedHour(report.getHour(), weather, report.getDemandKw()));
        hoursSinceTraining++;
    }

    /** The current models, retrained first if they are out of date. */
    public synchronized TrainedModels models(GridSnapshot grid) {
        String signature = grid.signature();
        boolean villageChanged = models != null && !signature.equals(trainedForSignature);
        if (villageChanged) {
            observed.clear(); // old hours were measured with different buildings: no longer true
        }
        if (models == null || villageChanged || hoursSinceTraining >= RETRAIN_EVERY_HOURS) {
            models = trainer.train(grid, List.copyOf(observed));
            trainedForSignature = signature;
            hoursSinceTraining = 0;
        }
        return models;
    }

    /**
     * @param weatherAhead weather for each coming hour (HORIZON items)
     * @param weatherSource "live" or "persistence", shown to the user
     */
    public Forecast forecast(GridSnapshot grid, List<Weather> weatherAhead, String weatherSource) {
        TrainedModels m = models(grid);
        return new Forecast(grid.hour(), weatherSource, m, EnergyProjection.run(grid, m, weatherAhead));
    }

    /** Weather for the coming hours when nothing better is known: it stays as it is now. */
    public static List<Weather> persistence(Weather now) {
        return Collections.nCopies(HORIZON, now);
    }

    private void remember(ObservedHour o) {
        observed.addLast(o);
        if (observed.size() > MAX_OBSERVED) observed.removeFirst();
    }
}
