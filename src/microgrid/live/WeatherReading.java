package microgrid.live;

/**
 * One real weather measurement (or forecast) for one hour.
 * A RECORD: an immutable value object that only carries data.
 *
 * @param cloudCoverPct how much of the sky is covered by cloud, 0..100 %
 * @param windKmh       wind speed 10 m above the ground, km/h
 * @param solarWm2      sunlight reaching the ground ("shortwave radiation"), W per square metre
 */
public record WeatherReading(double cloudCoverPct, double windKmh, double solarWm2) { }
