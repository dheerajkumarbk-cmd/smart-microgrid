package microgrid.grid;

import microgrid.core.Json;

/**
 * One line of STEP 2: what the LoadBalancer decided for one building.
 * A Java RECORD = a small, immutable class that just carries data.
 * Java writes the constructor, getters, equals() and toString() for us.
 *
 * @param result "POWERED", "CUT" (not enough power) or "OFF" (disconnected by the operator)
 */
public record Decision(String building, String priority, double needKw, double leftBeforeKw, String result) {

    public String toJson() {
        return "{"
                + Json.field("building", building) + ","
                + Json.field("priority", priority) + ","
                + Json.field("need", needKw) + ","
                + Json.field("leftBefore", leftBeforeKw) + ","
                + Json.field("result", result)
                + "}";
    }
}
