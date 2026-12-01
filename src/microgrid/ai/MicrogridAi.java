package microgrid.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import microgrid.core.Weather;
import microgrid.grid.HourReport;
import microgrid.grid.Microgrid;
import microgrid.live.LiveOutlook;
import microgrid.live.PriceService;
import microgrid.notify.Notifier;

/**
 * FACADE: the one front door to the AI module. It connects the parts:
 *   Forecaster (machine learning + projection), Advisor (rules), AnomalyDetector (alerts).
 *
 * OBSERVER: it listens to the grid; after every simulated hour it checks for
 * unusual demand, records the hour for the next training, and warns about
 * shortages coming soon.
 */
public final class MicrogridAi {

    private final Microgrid grid;
    private final Forecaster forecaster;
    private final Advisor advisor = new Advisor();
    private final AnomalyDetector detector;
    private final PriceService prices = new PriceService();

    public MicrogridAi(Microgrid grid, Notifier notifier) {
        this.grid = grid;
        this.forecaster = new Forecaster(grid.getHistory(), grid.getWeather());
        this.detector = new AnomalyDetector(notifier);
        grid.addHourListener(this::onHour);
    }

    public Forecast forecast() {
        return forecast(GridSnapshot.of(grid));
    }

    public List<Advice> advice() {
        GridSnapshot snapshot = GridSnapshot.of(grid);
        return advisor.advise(forecast(snapshot), snapshot, prices.current());
    }

    private void onHour(HourReport report) {
        GridSnapshot snapshot = GridSnapshot.of(grid);
        TrainedModels models = forecaster.models(snapshot);
        // check BEFORE learning from this hour, otherwise the model would already "know" it
        detector.checkDemand(report, models.predictDemand(report.getHour(), snapshot.weather()));
        forecaster.recordHour(report, snapshot.weather());
        detector.checkShortage(forecast(snapshot), snapshot);
    }

    /**
     * Weather for the coming hours: the real hourly forecast in live mode (when it can be
     * fetched), otherwise "persistence" = assume the current weather stays.
     */
    private Forecast forecast(GridSnapshot snapshot) {
        if (snapshot.liveMode()) {
            Optional<List<Weather>> live = LiveOutlook.shared().nextHours();
            if (live.isPresent()) {
                return forecaster.forecast(snapshot, fillHorizon(live.get()), "live");
            }
        }
        return forecaster.forecast(snapshot, Forecaster.persistence(snapshot.weather()), "persistence");
    }

    /** Exactly HORIZON hours: extra hours are dropped, missing ones repeat the last known weather. */
    private static List<Weather> fillHorizon(List<Weather> hours) {
        List<Weather> filled = new ArrayList<>(hours.subList(0, Math.min(hours.size(), Forecaster.HORIZON)));
        while (filled.size() < Forecaster.HORIZON) filled.add(filled.get(filled.size() - 1));
        return filled;
    }
}
