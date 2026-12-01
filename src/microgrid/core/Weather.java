package microgrid.core;

/**
 * Weather changes how much power the renewable sources can produce.
 * sunFactor  : 0..1  -> how much sunlight reaches the solar panels
 * windFactor : 0..1  -> how strong the wind is for the turbine
 */
public enum Weather {
    SUNNY("Sunny", 1.00, 0.25),
    CLOUDY("Cloudy", 0.35, 0.50),
    STORMY("Stormy", 0.10, 0.95);

    private final String label;
    private final double sunFactor;
    private final double windFactor;

    Weather(String label, double sunFactor, double windFactor) {
        this.label = label;
        this.sunFactor = sunFactor;
        this.windFactor = windFactor;
    }

    public String getLabel()      { return label; }
    public double getSunFactor()  { return sunFactor; }
    public double getWindFactor() { return windFactor; }
}
