package microgrid.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import microgrid.core.Json;

/**
 * Everything the optimiser sends back: the best design, today's design for
 * comparison, the convergence curve and the cost-vs-reliability Pareto front.
 */
public record OptimizationReport(String algorithm, Objective objective, Evaluation best, Evaluation current,
                                 List<Optimizer.ConvergencePoint> convergence, List<Evaluation> pareto,
                                 int designsEvaluated, int runsPerDesign, int daysPerRun, long elapsedMs) {

    public OptimizationReport {
        convergence = List.copyOf(convergence);
        pareto = List.copyOf(pareto);
    }

    public String toJson() {
        List<String> conv = new ArrayList<>();
        for (Optimizer.ConvergencePoint p : convergence) {
            conv.add("{" + Json.field("generation", p.generation()) + ","
                    + Json.field("bestFitness", p.bestFitness()) + ","
                    + Json.field("meanFitness", p.meanFitness()) + "}");
        }
        List<String> front = new ArrayList<>();
        for (Evaluation e : pareto) front.add(e.toJson());
        return "{"
                + Json.field("algorithm", algorithm) + ","
                + Json.field("objective", objective.name().toLowerCase(Locale.ROOT)) + ","
                + "\"best\":" + best.toJson() + ","
                + "\"current\":" + current.toJson() + ","
                + "\"convergence\":" + Json.array(conv) + ","
                + "\"pareto\":" + Json.array(front) + ","
                + Json.field("designsEvaluated", designsEvaluated) + ","
                + Json.field("runsPerDesign", runsPerDesign) + ","
                + Json.field("daysPerRun", daysPerRun) + ","
                + Json.field("elapsedMs", (int) elapsedMs)
                + "}";
    }
}
