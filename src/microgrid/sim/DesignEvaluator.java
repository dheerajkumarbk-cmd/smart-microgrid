package microgrid.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/**
 * Gives a design its FITNESS score by running a short Monte Carlo with the smart
 * controller. Used by every optimiser (it is the "judge").
 *
 * Fairness: the random scenarios are created ONCE and reused for every candidate
 * (common random numbers). Otherwise a design could win just because it was lucky
 * enough to get sunnier weather.
 *
 * Results are remembered (a cache), because the optimiser often proposes the same
 * rounded design again; all remembered results also feed the Pareto front.
 */
public final class DesignEvaluator {

    private static final double DAYS_PER_YEAR = 365.0;

    private final GridModel model;
    private final List<Scenario> scenarios;
    private final double yearScale;
    private final Objective objective;
    private final CostModel costs;
    private final DispatchController controller = new SmartController(true);
    private final Map<SystemDesign, Evaluation> cache = new ConcurrentHashMap<>();

    public DesignEvaluator(GridModel model, ScenarioSettings settings, Objective objective, CostModel costs) {
        this.model = model;
        this.scenarios = IntStream.range(0, settings.runs())
                .mapToObj(i -> Scenario.generate(model, settings, i)).toList();
        this.yearScale = DAYS_PER_YEAR / settings.days();
        this.objective = objective;
        this.costs = costs;
    }

    /** Scores a design (thread-safe; several designs may be scored at the same time). */
    public Evaluation evaluate(SystemDesign design) {
        Evaluation known = cache.get(design);
        if (known != null) return known;

        GridModel candidate = model.withDesign(design);
        double hours = 0, shortHours = 0, unserved = 0, critical = 0, opCost = 0;
        for (Scenario s : scenarios) {
            RunResult r = GridSimulator.run(candidate, s, controller);
            hours += r.hours();
            shortHours += r.shortHours();
            unserved += r.unservedKwh();
            critical += r.criticalOutageHours();
            opCost += r.costRs();
        }
        int n = scenarios.size();
        double capex = costs.annualCapexRs(design);
        double opex = opCost / n * yearScale;
        double unservedYear = unserved / n * yearScale;
        double criticalYear = critical / n * yearScale;
        double fitness = capex + opex
                + objective.unservedRsPerKwh() * unservedYear
                + objective.criticalRsPerHour() * criticalYear;
        Evaluation e = new Evaluation(design, capex, opex, capex + opex, 100.0 * shortHours / hours,
                unservedYear, criticalYear, fitness);
        cache.putIfAbsent(design, e);
        return e;
    }

    /** Every design scored so far. */
    public List<Evaluation> evaluated() {
        return new ArrayList<>(cache.values());
    }
}
