package microgrid.sim;

/**
 * Totals of ONE simulated scenario (an immutable value object).
 *
 * @param shortHours          hours in which at least one building did not get power
 * @param unservedKwh         energy the buildings wanted but did not get
 * @param criticalOutageHours building-hours that a CRITICAL building (hospital) was dark
 * @param dieselHours         hours in which the diesel generator ran
 * @param batteryKwh          energy taken out of the battery
 * @param buildingOutageHours hours each building was cut (same order as the model's buildings)
 * @param switchingActions    times a building was switched on/off or the diesel started/stopped:
 *                            decisions a human operator would otherwise make by hand
 */
public record RunResult(int hours, int shortHours, double unservedKwh, double criticalOutageHours,
                        double costRs, int dieselHours, double dieselKwh, double batteryKwh, double co2Kg,
                        double renewableKwh, double suppliedKwh, double[] buildingOutageHours,
                        int switchingActions) {

    public RunResult {
        buildingOutageHours = buildingOutageHours.clone();
    }

    @Override
    public double[] buildingOutageHours() {
        return buildingOutageHours.clone();
    }

    /** Outage hours of one building, without copying the whole array. */
    public double outageHoursOf(int building) {
        return buildingOutageHours[building];
    }
}
