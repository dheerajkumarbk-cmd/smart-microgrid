package microgrid.sources;

import microgrid.core.Json;
import microgrid.core.Weather;

/**
 * INHERITANCE: a Battery IS A PowerSource (it gives power back at night).
 *
 * ENCAPSULATION showcase: the stored energy (chargeKwh) is PRIVATE.
 * Nobody can write "battery.chargeKwh = 500". It only changes through
 * charge() and deliver(), which make sure it never goes below 0%
 * or above 100%.
 */
public class Battery extends PowerSource {

    private final double storageKwh;   // total size of the battery
    private double chargeKwh;          // energy stored right now (PRIVATE!)
    private double chargedThisHourKw;  // how much was stored this hour
    private double snapshotKwh;        // saved value, so an hour can be re-calculated

    /**
     * @param maxRateKw    fastest it can charge or discharge
     * @param storageKwh   how much energy it can hold
     * @param startPercent starting charge level
     */
    public Battery(String name, double maxRateKw, double storageKwh, double startPercent) {
        super(name, maxRateKw, 1.0); // small cost for battery wear
        this.storageKwh = storageKwh;
        this.chargeKwh = storageKwh * clamp(startPercent, 0, 100) / 100.0;
    }

    @Override
    public double getAvailablePower(int hour, Weather weather) {
        // Limited both by the max rate and by how much is stored
        return Math.min(getCapacityKw(), chargeKwh);
    }

    @Override
    public void deliver(double kw) {
        super.deliver(kw);                          // reuse the parent's behaviour
        chargeKwh = Math.max(0, chargeKwh - kw);    // then drain (never below 0)
        chargedThisHourKw = 0;
    }

    /**
     * Store surplus energy. Returns how much was actually accepted
     * (limited by max rate and remaining space).
     */
    public double charge(double kw) {
        double space = storageKwh - chargeKwh;
        double accepted = clamp(Math.min(kw, getCapacityKw()), 0, space);
        chargeKwh += accepted;
        chargedThisHourKw = accepted;
        return accepted;
    }

    public double getStorageKwh()       { return storageKwh; }
    public double getChargeKwh()        { return chargeKwh; }
    public double getChargedThisHourKw() { return chargedThisHourKw; }

    public double getChargePercent() {
        return chargeKwh / storageKwh * 100.0;
    }

    public void saveSnapshot()    { snapshotKwh = chargeKwh; }
    public void restoreSnapshot() { chargeKwh = snapshotKwh; chargedThisHourKw = 0; }

    @Override
    public String getType() { return "Battery"; }

    @Override
    public boolean isRenewable() { return false; } // it only stores energy

    @Override
    protected String extraJson() {
        return "," + Json.field("chargePercent", getChargePercent())
             + "," + Json.field("storageKwh", storageKwh)
             + "," + Json.field("chargingKw", chargedThisHourKw);
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
