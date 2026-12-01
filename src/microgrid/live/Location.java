package microgrid.live;

/** Where the village is (immutable record). Only lat/lon are ever sent to the weather service. */
public record Location(String name, double latitude, double longitude) { }
