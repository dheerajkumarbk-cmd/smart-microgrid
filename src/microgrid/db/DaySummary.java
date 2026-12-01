package microgrid.db;

import microgrid.core.JsonBuilder;

/** One row of the per-day report: the day number plus its totals (COMPOSITION). */
public record DaySummary(int day, ReadingSummary totals) {

    public String toJson() {
        return totals.addTo(new JsonBuilder().add("day", day)).build();
    }
}
