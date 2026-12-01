package microgrid.sim;

import java.util.ArrayList;
import java.util.List;

import microgrid.core.Weather;
import microgrid.sources.Battery;
import microgrid.sources.DieselGenerator;
import microgrid.sources.SolarPanel;
import microgrid.sources.WindTurbine;

/**
 * The SCENARIO ENGINE: plays one scenario hour by hour with the same 4 steps as the
 * live grid, but on its own fresh equipment, so the real grid is never touched.
 *
 * It REUSES the project's real source classes (SolarPanel, WindTurbine, Battery,
 * DieselGenerator), so the sun curve, the wind gusts and the battery limits are
 * exactly the same rules as on the dashboard. The only things added are random
 * demand changes and breakdowns, which come from the Scenario.
 *
 * The decisions (who gets power, which source goes first) are delegated to a
 * DispatchController (STRATEGY pattern).
 */
public final class GridSimulator {

    private GridSimulator() { }   // only static methods

    /** Plays a whole scenario and returns its totals. */
    public static RunResult run(GridModel model, Scenario scenario, DispatchController controller) {
        Plant plant = Plant.build(model);
        List<PlantSource> sources = plant.sources();
        List<BuildingProfile> buildings = model.buildings();
        int n = buildings.size();

        double[] demand = new double[n];
        double[] outageHours = new double[n];
        boolean[] servedBefore = null;
        boolean dieselWasOn = false;

        int shortHours = 0, dieselHours = 0, switching = 0;
        double unserved = 0, critical = 0, cost = 0, co2 = 0;
        double dieselKwh = 0, batteryKwh = 0, renewableKwh = 0, suppliedKwh = 0;

        for (int t = 0; t < scenario.hours(); t++) {
            int hour = (model.startHour() + t) % 24;
            Weather weather = scenario.weatherAt(t);

            // STEP 1: how much can each working source give? (broken ones give 0)
            double[] available = new double[sources.size()];
            double totalAvailable = 0, renewableAvailable = 0;
            for (int i = 0; i < sources.size(); i++) {
                PlantSource p = sources.get(i);
                available[i] = scenario.isDown(p.kind(), t) ? 0 : p.source().getAvailablePower(hour, weather);
                totalAvailable += available[i];
                if (p.source().isRenewable()) renewableAvailable += available[i];
            }

            // STEP 2: the controller decides which buildings are powered.
            for (int b = 0; b < n; b++) demand[b] = buildings.get(b).demandAt(hour) * scenario.demandFactor(t, b);
            boolean[] served = controller.chooseServed(buildings, demand, totalAvailable);
            double used = 0, cut = 0;
            for (int b = 0; b < n; b++) {
                if (served[b]) { used += demand[b]; continue; }
                if (demand[b] <= 1e-9) continue;              // nothing was needed, so nothing was lost
                cut += demand[b];
                outageHours[b]++;
                if (buildings.get(b).isCritical()) critical++;
            }
            if (cut > 1e-6) shortHours++;
            unserved += cut;
            suppliedKwh += used;
            if (servedBefore != null) {
                for (int b = 0; b < n; b++) if (served[b] != servedBefore[b]) switching++;
            }
            servedBefore = served;

            // STEP 3: the controller splits the load between the sources.
            double[] split = controller.dispatch(
                    new DispatchController.HourView(sources, available, hour, weather, buildings), used);
            double renewableUsed = 0;
            boolean dieselOn = false;
            for (int i = 0; i < sources.size(); i++) {
                PlantSource p = sources.get(i);
                double give = split[i];
                p.source().deliver(give);
                cost += give * p.source().getCostPerKwh();
                co2 += give * p.source().getCo2PerKwh();
                if (p.source().isRenewable()) renewableUsed += give;
                if (p.kind() == Equipment.BATTERY) batteryKwh += give;
                if (p.kind() == Equipment.DIESEL && give > 0.05) {
                    dieselOn = true;
                    dieselKwh += give;
                }
            }
            renewableKwh += renewableUsed;
            if (dieselOn) dieselHours++;
            if (dieselOn != dieselWasOn) switching++;
            dieselWasOn = dieselOn;

            // STEP 4: put leftover clean energy into the battery (if it is working).
            double surplus = renewableAvailable - renewableUsed;
            if (surplus > 0.5 && plant.battery() != null && !scenario.isDown(Equipment.BATTERY, t)) {
                plant.battery().charge(surplus);
            }
        }
        return new RunResult(scenario.hours(), shortHours, unserved, critical, cost, dieselHours, dieselKwh,
                batteryKwh, co2, renewableKwh, suppliedKwh, outageHours, switching);
    }

    /** Fresh source objects for one scenario, built from the design sizes (size 0 = not installed). */
    private record Plant(List<PlantSource> sources, Battery battery) {

        static Plant build(GridModel model) {
            SystemDesign d = model.design();
            List<PlantSource> list = new ArrayList<>();
            Battery battery = null;
            // Same order as the live grid, so equal-cost sources are used in the same order.
            if (d.solarKw() > 0) list.add(new PlantSource(Equipment.SOLAR, new SolarPanel("Solar", d.solarKw())));
            if (d.windKw() > 0) list.add(new PlantSource(Equipment.WIND, new WindTurbine("Wind", d.windKw())));
            if (d.batteryKwh() > 0 && d.batteryRateKw() > 0) {
                battery = new Battery("Battery", d.batteryRateKw(), d.batteryKwh(), model.batteryStartPercent());
                list.add(new PlantSource(Equipment.BATTERY, battery));
            }
            if (d.dieselKw() > 0) list.add(new PlantSource(Equipment.DIESEL, new DieselGenerator("Diesel", d.dieselKw())));
            return new Plant(List.copyOf(list), battery);
        }
    }
}
