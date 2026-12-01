package microgrid.sim;

/**
 * How much the equipment costs to BUY, spread over its lifetime as a yearly amount.
 *
 * Spreading the price ("annualising") uses the capital recovery factor: the fixed
 * yearly payment that pays back a loan of the purchase price over the lifetime at
 * a given interest rate. This lets us add a one-time purchase to yearly running
 * costs fairly.
 *
 * @param solarRsPerKw    purchase price of solar panels per kW
 * @param batteryRsPerKwh purchase price of battery storage per kWh
 * @param dieselRsPerKw   purchase price of a diesel generator per kW
 */
public record CostModel(double solarRsPerKw, double batteryRsPerKwh, double dieselRsPerKw) {

    /** Rough 2026 Indian prices for small village systems (editable in the request). */
    public static final CostModel DEFAULT = new CostModel(40_000, 15_000, 12_000);

    private static final double INTEREST_RATE = 0.08;
    private static final int SOLAR_YEARS = 25;
    private static final int BATTERY_YEARS = 10;
    private static final int DIESEL_YEARS = 15;

    public CostModel {
        if (solarRsPerKw < 0 || batteryRsPerKwh < 0 || dieselRsPerKw < 0) {
            throw new IllegalArgumentException("Equipment prices cannot be negative.");
        }
    }

    /** Yearly share of the purchase price of the solar, battery and diesel in a design. */
    public double annualCapexRs(SystemDesign d) {
        return d.solarKw() * solarRsPerKw * recoveryFactor(SOLAR_YEARS)
                + d.batteryKwh() * batteryRsPerKwh * recoveryFactor(BATTERY_YEARS)
                + d.dieselKw() * dieselRsPerKw * recoveryFactor(DIESEL_YEARS);
    }

    /** r(1+r)^n / ((1+r)^n - 1): the share of the price paid back each year. */
    private static double recoveryFactor(int years) {
        double growth = Math.pow(1 + INTEREST_RATE, years);
        return INTEREST_RATE * growth / (growth - 1);
    }
}
