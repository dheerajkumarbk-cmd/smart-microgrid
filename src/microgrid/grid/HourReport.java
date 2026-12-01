package microgrid.grid;

import java.util.ArrayList;
import java.util.List;

import microgrid.core.Json;

/**
 * An IMMUTABLE summary of one simulated hour (all fields final).
 * It also remembers HOW each decision was made (Step 2 and Step 3),
 * so the dashboard can explain the hour line by line.
 */
public final class HourReport {

    private final int hour;
    private final double demandKw;
    private final double suppliedKw;
    private final double capacityKw;
    private final double renewableKw;
    private final double costRupees;
    private final double co2Kg;
    private final double batteryPercent;
    private final double storedKw;      // Step 4: put into the battery
    private final double wastedKw;      // Step 4: clean energy that could not be used or stored
    private final List<String> events;
    private final List<Decision> decisions;   // Step 2, one per building
    private final List<Dispatch> dispatches;  // Step 3, one per source used

    public HourReport(int hour, double demandKw, double suppliedKw, double capacityKw,
                      double renewableKw, double costRupees, double co2Kg, double batteryPercent,
                      double storedKw, double wastedKw,
                      List<String> events, List<Decision> decisions, List<Dispatch> dispatches) {
        this.hour = hour;
        this.demandKw = demandKw;
        this.suppliedKw = suppliedKw;
        this.capacityKw = capacityKw;
        this.renewableKw = renewableKw;
        this.costRupees = costRupees;
        this.co2Kg = co2Kg;
        this.batteryPercent = batteryPercent;
        this.storedKw = storedKw;
        this.wastedKw = wastedKw;
        this.events = List.copyOf(events);          // copies, so nobody can change them later
        this.decisions = List.copyOf(decisions);
        this.dispatches = List.copyOf(dispatches);
    }

    public int getHour()               { return hour; }
    public double getDemandKw()        { return demandKw; }
    public double getSuppliedKw()      { return suppliedKw; }
    public double getCapacityKw()      { return capacityKw; }
    public double getRenewableKw()     { return renewableKw; }
    public double getCostRupees()      { return costRupees; }
    public double getCo2Kg()           { return co2Kg; }
    public double getBatteryPercent()  { return batteryPercent; }
    public double getStoredKw()        { return storedKw; }
    public double getWastedKw()        { return wastedKw; }
    public List<String> getEvents()    { return events; }
    public List<Decision> getDecisions()   { return decisions; }
    public List<Dispatch> getDispatches()  { return dispatches; }

    public double getRenewablePercent() {
        return suppliedKw == 0 ? 0 : renewableKw / suppliedKw * 100.0;
    }

    public String toJson() {
        List<String> ev = new ArrayList<>();
        for (String e : events) ev.add(Json.str(e));
        List<String> dec = new ArrayList<>();
        for (Decision d : decisions) dec.add(d.toJson());
        List<String> dis = new ArrayList<>();
        for (Dispatch d : dispatches) dis.add(d.toJson());

        return "{"
                + Json.field("hour", hour) + ","
                + Json.field("demand", demandKw) + ","
                + Json.field("supplied", suppliedKw) + ","
                + Json.field("unmet", demandKw - suppliedKw) + ","
                + Json.field("capacity", capacityKw) + ","
                + Json.field("renewable", renewableKw) + ","
                + Json.field("renewablePercent", getRenewablePercent()) + ","
                + Json.field("cost", costRupees) + ","
                + Json.field("co2", co2Kg) + ","
                + Json.field("battery", batteryPercent) + ","
                + Json.field("stored", storedKw) + ","
                + Json.field("wasted", wastedKw) + ","
                + "\"events\":" + Json.array(ev) + ","
                + "\"decisions\":" + Json.array(dec) + ","
                + "\"dispatches\":" + Json.array(dis)
                + "}";
    }

    /** Smaller version used for the 24-hour chart. */
    public String toHistoryJson() {
        return "{"
                + Json.field("hour", hour) + ","
                + Json.field("demand", demandKw) + ","
                + Json.field("supplied", suppliedKw) + ","
                + Json.field("renewable", renewableKw) + ","
                + Json.field("battery", batteryPercent)
                + "}";
    }
}
