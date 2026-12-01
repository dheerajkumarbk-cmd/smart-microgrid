package microgrid.db;

import microgrid.core.JsonBuilder;

/**
 * Totals over a group of hourly readings (one day, or all days).
 * Every field comes from an SQL AGGREGATE function (COUNT, SUM, AVG, MIN).
 * Each reading covers one hour, so summing kW over hours gives kWh.
 */
public record ReadingSummary(int hours, double demandKwh, double suppliedKwh, double costRs, double co2Kg,
                             int shortageHours, double avgRenewablePercent, double minBatteryPercent) {

    public double unmetKwh() {
        return demandKwh - suppliedKwh;
    }

    /** Adds the summary fields to a JSON object that is being built. */
    public JsonBuilder addTo(JsonBuilder json) {
        return json
                .add("hours", hours)
                .add("demandKwh", demandKwh)
                .add("suppliedKwh", suppliedKwh)
                .add("unmetKwh", unmetKwh())
                .add("costRs", costRs)
                .add("co2Kg", co2Kg)
                .add("shortageHours", shortageHours)
                .add("avgRenewablePercent", avgRenewablePercent)
                .add("minBatteryPercent", minBatteryPercent);
    }
}
