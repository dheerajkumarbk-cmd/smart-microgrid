package microgrid.sim;

import java.util.List;

/**
 * Anything that can search for a good equipment design (STRATEGY pattern again):
 * the genetic algorithm and simulated annealing both implement it, so the
 * HTTP handler does not care which one is used.
 */
public interface Optimizer {

    /** Short name shown in the reply, e.g. "Genetic algorithm". */
    String name();

    /**
     * Searches the design space.
     *
     * @param evaluator scores a design (lower fitness = better)
     * @param space     the allowed sizes
     * @param start     a known design to start from (usually the current one)
     * @param seed      start value for the random numbers (same seed = same answer)
     */
    Result search(DesignEvaluator evaluator, DesignSpace space, SystemDesign start, long seed);

    /** The best design found and how the search improved, step by step. */
    record Result(Evaluation best, List<ConvergencePoint> convergence) {
        public Result {
            convergence = List.copyOf(convergence);
        }
    }

    /** Progress after one generation (or one block of steps): best so far and the average. */
    record ConvergencePoint(int generation, double bestFitness, double meanFitness) { }
}
