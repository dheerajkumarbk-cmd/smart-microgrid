package microgrid.grid;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import microgrid.loads.Load;

/**
 * Decides WHO gets power when there is not enough for everyone.
 * Rule: serve buildings in priority order (Critical -> Low).
 * If a building does not fit in the remaining power, it is cut off
 * (this is called "load shedding"); smaller ones after it may still fit.
 */
public class LoadBalancer {

    /**
     * @param decisions filled with one Decision per building, in the order they were checked
     * @return total kW actually given to buildings
     */
    public double distribute(List<Load> loads, double availableKw, int hour,
                             List<String> events, List<Decision> decisions) {
        List<Load> byPriority = new ArrayList<>(loads);
        byPriority.sort(Comparator.comparing(Load::getPriority)); // enum order: CRITICAL first

        double remaining = availableKw;
        double used = 0;
        for (Load load : byPriority) {
            double need = load.getDemand(hour);  // POLYMORPHISM: each building answers differently
            String priority = load.getPriority().getLabel();
            if (!load.isOn()) {                  // disconnected by the operator
                load.setPowered(false);
                decisions.add(new Decision(load.getName(), priority, need, remaining, "OFF"));
                continue;
            }
            if (need <= remaining + 1e-9) {
                load.setPowered(true);
                decisions.add(new Decision(load.getName(), priority, need, remaining, "POWERED"));
                remaining -= need;
                used += need;
            } else {
                load.setPowered(false);
                decisions.add(new Decision(load.getName(), priority, need, remaining, "CUT"));
                events.add(String.format("%s CUT OFF - needs %.0f kW, only %.0f kW left (%s priority)",
                        load.getName(), need, remaining, priority));
            }
        }
        return used;
    }
}
