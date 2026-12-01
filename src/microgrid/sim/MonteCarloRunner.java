package microgrid.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * MONTE CARLO SIMULATION: instead of guessing one "average" day, we play hundreds of
 * random possible futures (different weather, demand and breakdowns) and look at
 * the spread of results. That tells us not just "what usually happens" but also
 * "how bad can it get" (the 95th percentile) and "how likely is a blackout".
 *
 * Each scenario is replayed with BOTH controllers (common random numbers), so the
 * smart-vs-baseline difference is caused by the decisions, not by luck.
 * Scenarios are independent, so they run in PARALLEL on all CPU cores.
 */
public final class MonteCarloRunner {

    private final DispatchController smart;
    private final DispatchController baseline;

    public MonteCarloRunner(DispatchController smart, DispatchController baseline) {
        this.smart = smart;
        this.baseline = baseline;
    }

    /** Runs the whole study and returns both summaries. */
    public MonteCarloReport run(GridModel model, ScenarioSettings settings) {
        long start = System.nanoTime();

        // Each element = the same scenario played by both controllers.
        List<RunResult[]> pairs = IntStream.range(0, settings.runs()).parallel()
                .mapToObj(i -> {
                    Scenario scenario = Scenario.generate(model, settings, i);
                    return new RunResult[] {
                            GridSimulator.run(model, scenario, smart),
                            GridSimulator.run(model, scenario, baseline) };
                })
                .toList();

        List<RunResult> smartRuns = new ArrayList<>();
        List<RunResult> baselineRuns = new ArrayList<>();
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (RunResult[] pair : pairs) {
            smartRuns.add(pair[0]);
            baselineRuns.add(pair[1]);
            for (RunResult r : pair) {
                lo = Math.min(lo, r.costRs());
                hi = Math.max(hi, r.costRs());
            }
        }
        ControllerSummary s = ControllerSummary.of(smartRuns, model.buildings(), lo, hi);
        ControllerSummary b = ControllerSummary.of(baselineRuns, model.buildings(), lo, hi);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        return new MonteCarloReport(settings, model.design(), smart.name(), s, baseline.name(), b, elapsedMs);
    }
}
