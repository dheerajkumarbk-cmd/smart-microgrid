package microgrid.village;

/**
 * What the user wants to change in a building (the body of PUT /api/buildings/{id}).
 * Every field is optional: null means "keep the current value".
 */
public record BuildingChanges(String name, Double ratedKw, Integer x, Integer y, String notes) { }
