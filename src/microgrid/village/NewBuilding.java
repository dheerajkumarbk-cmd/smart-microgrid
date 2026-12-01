package microgrid.village;

/**
 * What the user sends to add a building (the body of POST /api/buildings).
 *
 * @param ratedKw null means "use the default rating of the type"
 * @param notes   may be null
 */
public record NewBuilding(String name, String type, int x, int y, Double ratedKw, String notes) { }
