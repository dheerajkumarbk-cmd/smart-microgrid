package microgrid.grid;

/**
 * RECORD: an immutable "row" of data. Java writes the constructor, the getters,
 * equals(), hashCode() and toString() for us.
 * One Decision = what the LoadBalancer decided for one building in one hour.
 *
 * @param result "POWERED", "CUT" or "OFF"
 */
public record Decision(String building, String priority, double needKw, double leftBeforeKw, String result) { }
