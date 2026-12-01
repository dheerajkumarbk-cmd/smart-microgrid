package microgrid.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * SIMULATED ANNEALING: a second optimiser behind the same Optimizer interface.
 *
 * The idea comes from cooling hot metal slowly. We keep ONE design and try a small
 * random change each step:
 *   - if the change is better, we always keep it;
 *   - if it is worse, we may STILL keep it, with probability exp(-worseBy / temperature).
 * At the start the "temperature" is high, so the search wanders freely and can
 * escape a poor local valley. The temperature drops every step, so at the end it
 * only accepts improvements and settles in a good design.
 *
 * It uses the same number of evaluations as the genetic algorithm
 * (generations x population), reported in blocks of "population" steps.
 */
public final class SimulatedAnnealing implements Optimizer {

    private static final double START_TEMPERATURE_SHARE = 0.05;  // of the starting fitness
    private static final double FINAL_TEMPERATURE_RATIO = 1e-3;
    private static final double MAX_STEP = 0.15;                  // share of the range when hot
    private static final double MIN_STEP = 0.02;                  // share of the range when cold

    private final int stepsPerBlock;
    private final int blocks;

    public SimulatedAnnealing(int stepsPerBlock, int blocks) {
        if (stepsPerBlock < 1 || blocks < 1) throw new IllegalArgumentException("steps must be at least 1");
        this.stepsPerBlock = stepsPerBlock;
        this.blocks = blocks;
    }

    @Override
    public String name() { return "Simulated annealing"; }

    @Override
    public Result search(DesignEvaluator evaluator, DesignSpace space, SystemDesign start, long seed) {
        SplittableRandom rng = new SplittableRandom(seed);
        Evaluation current = evaluator.evaluate(space.toDesign(space.genesOf(start)));
        Evaluation best = current;

        double startTemp = Math.max(1, START_TEMPERATURE_SHARE * current.fitness());
        int totalSteps = stepsPerBlock * blocks;
        double cooling = Math.pow(FINAL_TEMPERATURE_RATIO, 1.0 / totalSteps);   // T shrinks by this each step
        double temperature = startTemp;

        List<ConvergencePoint> convergence = new ArrayList<>();
        for (int block = 0; block < blocks; block++) {
            double sum = 0;
            for (int step = 0; step < stepsPerBlock; step++) {
                double heat = temperature / startTemp;                    // 1 when hot, near 0 when cold
                double stepShare = MIN_STEP + (MAX_STEP - MIN_STEP) * Math.sqrt(heat);
                Evaluation candidate = evaluator.evaluate(space.toDesign(neighbour(current, space, stepShare, rng)));
                sum += candidate.fitness();

                double worseBy = candidate.fitness() - current.fitness();
                if (worseBy <= 0 || rng.nextDouble() < Math.exp(-worseBy / temperature)) current = candidate;
                if (current.fitness() < best.fitness()) best = current;
                temperature *= cooling;
            }
            convergence.add(new ConvergencePoint(block, best.fitness(), sum / stepsPerBlock));
        }
        return new Result(best, convergence);
    }

    /** A random nearby design: every size moves by a small bell-curve amount. */
    private static double[] neighbour(Evaluation from, DesignSpace space, double stepShare, SplittableRandom rng) {
        double[] genes = space.genesOf(from.design());
        for (int i = 0; i < genes.length; i++) {
            genes[i] += rng.nextGaussian() * stepShare * space.range(i).width();
        }
        return genes;
    }
}
