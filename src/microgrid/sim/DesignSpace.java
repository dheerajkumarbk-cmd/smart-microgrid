package microgrid.sim;

import java.util.random.RandomGenerator;

/**
 * The SEARCH SPACE of the optimiser: the allowed range of each size, and the step
 * it is rounded to (so the answer reads "260 kW", not "259.37 kW").
 * A design is handled as 3 numbers ("genes"): [solarKw, batteryKwh, dieselKw].
 *
 * @param base the current design; wind and the battery's speed per kWh are copied from it
 */
public record DesignSpace(Range solar, Range battery, Range diesel, SystemDesign base) {

    public static final int GENES = 3;

    /** Allowed values of one size: min..max in steps of step. */
    public record Range(double min, double max, double step) {
        public Range {
            if (min < 0 || max < min) throw new IllegalArgumentException("A range needs 0 <= min <= max.");
        }

        public double width() { return max - min; }

        double snap(double v) {
            double clamped = Math.max(min, Math.min(max, v));
            double rounded = Math.round(clamped / step) * step;
            return Math.max(min, Math.min(max, rounded));
        }
    }

    public Range range(int gene) {
        return switch (gene) {
            case 0 -> solar;
            case 1 -> battery;
            default -> diesel;
        };
    }

    /** A random design inside the ranges. */
    public double[] randomGenes(RandomGenerator rng) {
        double[] g = new double[GENES];
        for (int i = 0; i < GENES; i++) g[i] = range(i).min() + rng.nextDouble() * range(i).width();
        return g;
    }

    public double[] genesOf(SystemDesign d) {
        return new double[] { d.solarKw(), d.batteryKwh(), d.dieselKw() };
    }

    /** Turns genes into a real design: clamped into the ranges and rounded to the steps. */
    public SystemDesign toDesign(double[] genes) {
        return base.resize(solar.snap(genes[0]), battery.snap(genes[1]), diesel.snap(genes[2]));
    }
}
