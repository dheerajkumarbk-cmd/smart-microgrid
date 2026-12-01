package microgrid.sim;

/**
 * The knobs of a Monte Carlo study (an immutable value object).
 *
 * @param runs            how many random scenarios to simulate
 * @param days            length of each scenario in days
 * @param weather         share of sunny / cloudy / stormy hours
 * @param demandNoisePct  random +/- change in each building's demand (standard deviation, %)
 * @param failureRatePct  chance per day that a piece of equipment breaks down for 2-6 hours
 * @param seed            start value for the random numbers (same seed = same results)
 */
public record ScenarioSettings(int runs, int days, WeatherMix weather, double demandNoisePct,
                               double failureRatePct, long seed) {

    public ScenarioSettings {
        if (runs < 1 || days < 1) throw new IllegalArgumentException("runs and days must be at least 1");
        if (demandNoisePct < 0 || failureRatePct < 0 || failureRatePct > 100) {
            throw new IllegalArgumentException("noise and failure rate must be between 0 and 100 percent");
        }
    }

    public int hours() {
        return days * 24;
    }
}
