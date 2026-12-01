package microgrid.sim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A NAIVE manual operator, used as the "before" picture to measure what the smart
 * controller is worth:
 *   STEP 2 - no priorities: when power is short, switch off the BIGGEST building
 *            first, then the next biggest, until the rest fits. The hospital is
 *            treated like any other building.
 *   STEP 3 - solar and wind first (they come for free), then start the DIESEL as soon
 *            as they fall short; the battery is only touched when the diesel is at
 *            full power. No look-ahead: it does not plan the battery for the night.
 * Physics (battery limits, weather, breakdowns) are exactly the same as for the smart one.
 */
public final class BaselineController implements DispatchController {

    @Override
    public String name() { return "Baseline (manual operator)"; }

    @Override
    public boolean[] chooseServed(List<BuildingProfile> buildings, double[] demandKw, double availableKw) {
        boolean[] served = new boolean[buildings.size()];
        double total = 0;
        for (int i = 0; i < served.length; i++) {
            served[i] = true;
            total += demandKw[i];
        }
        List<Integer> largestFirst = new ArrayList<>();
        for (int i = 0; i < served.length; i++) largestFirst.add(i);
        largestFirst.sort(Comparator.comparingDouble((Integer i) -> demandKw[i]).reversed());

        for (int i : largestFirst) {
            if (total <= availableKw + 1e-9) break;
            served[i] = false;                       // cut the biggest remaining building
            total -= demandKw[i];
        }
        return served;
    }

    @Override
    public double[] dispatch(HourView hour, double neededKw) {
        List<PlantSource> sources = hour.sources();
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < sources.size(); i++) order.add(i);
        order.sort(Comparator.comparingInt(i -> switch (sources.get(i).kind()) {
            case SOLAR, WIND -> 0;
            case DIESEL -> 1;
            case BATTERY -> 2;
        }));
        double[] give = new double[sources.size()];
        DispatchController.fill(order.stream().mapToInt(Integer::intValue).toArray(), hour.availableKw(), neededKw, give);
        return give;
    }
}
