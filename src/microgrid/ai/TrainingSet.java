package microgrid.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import microgrid.core.Weather;

/**
 * The examples the three models learn from.
 *
 * WHERE THE DATA COMES FROM:
 *   1. 30 simulated days (720 hours) of the CURRENT village: for each hour the weather
 *      comes from a Markov chain, and we ask the real buildings and panels what they
 *      would use / make. Then we add about 5% random noise (a bell curve, "Gaussian"),
 *      because real meters are never perfectly smooth. A fixed random seed makes the
 *      data the same on every run, so results can be repeated.
 *   2. The real hours the grid has already simulated (demand only, because the
 *      report does not split solar and wind).
 */
public record TrainingSet(List<Sample> demand, List<Sample> solar, List<Sample> wind) {

    static final int DAYS = 30;
    static final double NOISE = 0.05;
    private static final long SEED = 42;

    public TrainingSet {
        demand = List.copyOf(demand);
        solar = List.copyOf(solar);
        wind = List.copyOf(wind);
    }

    static TrainingSet create(GridSnapshot grid, List<ObservedHour> observed,
                              FeatureBuilder demandFeatures, FeatureBuilder solarFeatures,
                              FeatureBuilder windFeatures) {
        Random random = new Random(SEED);
        WeatherChain chain = new WeatherChain(random);
        List<Sample> demand = new ArrayList<>();
        List<Sample> solar = new ArrayList<>();
        List<Sample> wind = new ArrayList<>();

        for (int i = 0; i < DAYS * 24; i++) {
            int hour = i % 24;
            Weather weather = chain.next();
            demand.add(new Sample(demandFeatures.build(hour, weather),
                    noisy(grid.connectedDemand(hour), random)));
            solar.add(new Sample(solarFeatures.build(hour, weather),
                    noisy(grid.available("Solar", hour, weather), random)));
            wind.add(new Sample(windFeatures.build(hour, weather),
                    noisy(grid.available("Wind", hour, weather), random)));
        }
        for (ObservedHour o : observed) {
            demand.add(new Sample(demandFeatures.build(o.hour(), o.weather()), o.demandKw()));
        }
        return new TrainingSet(demand, solar, wind);
    }

    /** value * (1 + 5% * a random number from a bell curve), never below 0. */
    private static double noisy(double value, Random random) {
        return Math.max(0, value * (1 + NOISE * random.nextGaussian()));
    }
}
