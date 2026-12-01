package microgrid.sim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import microgrid.core.Weather;
import microgrid.sources.Battery;

/**
 * The project's own logic:
 *   STEP 2 - serve buildings in PRIORITY order (Critical first). A building that
 *            does not fit in the power left is cut, but smaller, less important
 *            buildings after it may still fit.
 *   STEP 3 - MERIT ORDER: take power from the cheapest source first
 *            (solar and wind are free, the battery costs a little wear, diesel is last).
 *
 * Optional NIGHT RESERVE (look-ahead), on by default in the simulation lab:
 * the battery is the cheapest backup, but if it is emptied early in the evening the
 * buildings may go dark later in the night, when the diesel alone is too small.
 * With the reserve on, the controller looks ahead to the hours until solar and wind
 * cover the demand again, works out how much battery energy those hours will NEED
 * (what wind, sun and a fully running diesel cannot give), and keeps that much in
 * the battery. The diesel covers the rest now. If power is still short even with the
 * diesel at full power, the reserve is used after all (cutting now or later is the same).
 * With the reserve off it behaves EXACTLY like the live dashboard (this was checked:
 * a sunny day reproduces the live grid hour by hour).
 */
public final class SmartController implements DispatchController {

    private static final int MAX_LOOK_AHEAD_HOURS = 24;
    private static final double SAFETY_MARGIN = 1.15;

    private final boolean nightReserve;

    /** @param nightReserve true = keep battery energy for the coming night (look-ahead) */
    public SmartController(boolean nightReserve) {
        this.nightReserve = nightReserve;
    }

    @Override
    public String name() { return nightReserve ? "Smart (with night reserve)" : "Smart (live rules)"; }

    @Override
    public boolean[] chooseServed(List<BuildingProfile> buildings, double[] demandKw, double availableKw) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < buildings.size(); i++) order.add(i);
        // Stable sort, like the live LoadBalancer: equal priorities keep their list order.
        order.sort(Comparator.comparing(i -> buildings.get(i).priority()));

        boolean[] served = new boolean[buildings.size()];
        double remaining = availableKw;
        for (int i : order) {
            if (demandKw[i] <= remaining + 1e-9) {
                served[i] = true;
                remaining -= demandKw[i];
            }
        }
        return served;
    }

    @Override
    public double[] dispatch(HourView hour, double neededKw) {
        List<PlantSource> sources = hour.sources();
        int[] merit = meritOrder(sources);
        double[] give = new double[sources.size()];
        if (!nightReserve) {
            DispatchController.fill(merit, hour.availableKw(), neededKw, give);
            return give;
        }
        // Pass 1: merit order, but the battery may only use energy above the reserve.
        double[] limits = hour.availableKw().clone();
        for (int i = 0; i < sources.size(); i++) {
            if (sources.get(i).source() instanceof Battery battery) {
                double spare = Math.max(0, battery.getChargeKwh() - reserveKwh(hour, battery));
                limits[i] = Math.min(limits[i], spare);
            }
        }
        double left = DispatchController.fill(merit, limits, neededKw, give);
        // Pass 2: still short even with full diesel? Then the reserve is used now.
        DispatchController.fill(merit, hour.availableKw(), left, give);
        return give;
    }

    /** Cheapest first; equal costs keep the plant order (the same as the live grid). */
    private static int[] meritOrder(List<PlantSource> sources) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < sources.size(); i++) order.add(i);
        order.sort(Comparator.comparingDouble(i -> sources.get(i).source().getCostPerKwh()));
        return order.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * LOOK-AHEAD: battery energy (kWh) that will be needed in the coming hours, until
     * solar + wind alone can cover the demand again (then the battery refills).
     * For each of those hours: demand (plus a 15% safety margin for surprises) minus
     * what solar, wind and the diesel at full power can give, limited by how fast the
     * battery can discharge. It uses each building's normal daily demand.
     *
     * It is CAUTIOUS about the weather: a sunny sky is planned as if it could turn
     * cloudy (a stormy one stays stormy). Tested over 200 random months: planning
     * with "the sun stays" saved about 10% fuel money but left about 10% more energy
     * unserved at night than a manual operator. Planning cautiously serves at least as
     * much energy as the manual operator and keeps the hospital powered far more often,
     * so reliability comes first.
     */
    private static double reserveKwh(HourView hour, Battery battery) {
        Weather planned = hour.weather() == Weather.SUNNY ? Weather.CLOUDY : hour.weather();
        double reserve = 0;
        for (int k = 1; k <= MAX_LOOK_AHEAD_HOURS; k++) {
            int h = (hour.hourOfDay() + k) % 24;
            double clean = 0, diesel = 0;
            for (PlantSource p : hour.sources()) {
                switch (p.kind()) {
                    case SOLAR, WIND -> clean += p.source().getAvailablePower(h, planned);
                    case DIESEL -> diesel += p.source().getCapacityKw();
                    case BATTERY -> { }
                }
            }
            double demand = 0;
            for (BuildingProfile b : hour.buildings()) demand += b.demandAt(h) * SAFETY_MARGIN;
            if (clean >= demand) break;                       // clean surplus again: the battery refills
            reserve += Math.max(0, Math.min(battery.getCapacityKw(), demand - clean - diesel));
        }
        return reserve;
    }
}
