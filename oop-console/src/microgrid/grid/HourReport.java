package microgrid.grid;

import java.util.List;

/**
 * RECORD (immutable): everything that happened in one simulated hour.
 * Once created it can never change, so it is safe to keep in the history
 * and to hand to listeners.
 */
public record HourReport(int hour, double demandKw, double suppliedKw, double availableKw,
                         double renewableKw, double costRs, double co2Kg, double batteryPercent,
                         double storedKw, double wastedKw,
                         List<String> events, List<Decision> decisions, List<String> dispatches) {

    public HourReport {
        events = List.copyOf(events);          // defensive copies: nobody can change them later
        decisions = List.copyOf(decisions);
        dispatches = List.copyOf(dispatches);
    }

    public double unmetKw()          { return demandKw - suppliedKw; }
    public double renewablePercent() { return suppliedKw > 0 ? renewableKw / suppliedKw * 100 : 0; }
}
