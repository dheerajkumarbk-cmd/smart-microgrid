package microgrid.sources;

import microgrid.core.Weather;

/**
 * INHERITANCE: a WindTurbine IS A PowerSource.
 * Works day and night; output depends on how windy it is.
 */
public class WindTurbine extends PowerSource {

    public WindTurbine(String name, double capacityKw) {
        super(name, capacityKw, 0.0); // wind is free
    }

    @Override
    public double getAvailablePower(int hour, Weather weather) {
        // Wind is never perfectly steady: small rise and fall through the day
        double gust = 0.8 + 0.2 * Math.sin(hour / 3.0);
        return getCapacityKw() * weather.getWindFactor() * gust;
    }

    @Override
    public String getType() { return "Wind"; }

    @Override
    public boolean isRenewable() { return true; }
}
