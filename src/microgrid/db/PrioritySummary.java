package microgrid.db;

import microgrid.core.JsonBuilder;

/** One result row of the "buildings per priority" report. */
public record PrioritySummary(String priority, int priorityRank, int buildings,
                              int connectedBuildings, double ratedKw) {

    public String toJson() {
        return new JsonBuilder()
                .add("priority", priority)
                .add("priorityRank", priorityRank)
                .add("buildings", buildings)
                .add("connected", connectedBuildings)
                .add("ratedKw", ratedKw)
                .build();
    }
}
