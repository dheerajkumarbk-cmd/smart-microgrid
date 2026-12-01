package microgrid.sources;

import microgrid.core.Weather;

/**
 * INHERITANCE: a SolarPanel IS A PowerSource.
 * Produces power only in daytime, most at noon, less when cloudy.
 */
public class SolarPanel extends PowerSource {

    private static final int SUNRISE = 6;
    private static final int SUNSET = 18;

    public SolarPanel(String name, double capacityKw) {
        super(name, capacityKw, 0.0); // sunlight is free
    }

    @Override
    public double getAvailablePower(int hour, Weather weather) {
        if (hour < SUNRISE || hour > SUNSET) {
            return 0; // no sun at night
        }
        // Sun height: 0 at sunrise, 1 at noon, 0 at sunset
        double sunHeight = Math.sin(Math.PI * (hour - SUNRISE) / (SUNSET - SUNRISE));
        return getCapacityKw() * sunHeight * weather.getSunFactor();
    }

    @Override
    public String getType() { return "Solar"; }

    @Override
    public boolean isRenewable() { return true; }
}
