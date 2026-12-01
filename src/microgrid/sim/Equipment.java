package microgrid.sim;

/**
 * The four kinds of equipment in a scenario. Used to say which one is broken
 * at a given hour (random outages) and to find each source in a plant.
 */
public enum Equipment {
    SOLAR, WIND, BATTERY, DIESEL
}
