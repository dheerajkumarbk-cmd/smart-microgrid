package microgrid.grid;

import microgrid.core.Json;

/**
 * One line of STEP 3: how much power was taken from one source, and what it cost.
 * A Java RECORD (immutable data carrier), like Decision.
 */
public record Dispatch(String source, String type, double kw, double costRupees) {

    public String toJson() {
        return "{"
                + Json.field("source", source) + ","
                + Json.field("type", type) + ","
                + Json.field("kw", kw) + ","
                + Json.field("cost", costRupees)
                + "}";
    }
}
