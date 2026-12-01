package microgrid.sim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;

/**
 * GENETIC ALGORITHM: copies how nature improves living things over generations.
 *
 *   1. Start with a POPULATION of random designs (plus the current design).
 *   2. Score every design with the evaluator (its FITNESS; lower is better).
 *   3. Build the next generation:
 *        - ELITISM: the best 2 designs are copied unchanged, so the best answer is never lost.
 *        - SELECTION by TOURNAMENT: pick 3 designs at random, the best of them becomes a parent.
 *          Good designs win more often, but weaker ones still get a chance (keeps variety).
 *        - CROSSOVER (blend): a child takes each size from somewhere between its two
 *          parents' sizes (a little beyond them too), mixing their good features.
 *        - MUTATION: sometimes a size is nudged by a small random amount, so the search
 *          can find ideas that neither parent had.
 *   4. Repeat for a number of generations. The best fitness can only go down.
 */
public final class GeneticAlgorithm implements Optimizer {

    private static final int ELITES = 2;
    private static final int TOURNAMENT_SIZE = 3;
    private static final double CROSSOVER_RATE = 0.9;
    private static final double BLEND_ALPHA = 0.3;        // how far beyond the parents a child may go
    private static final double MUTATION_RATE = 0.3;      // chance per gene
    private static final double MUTATION_SIZE = 0.1;      // standard deviation, as a share of the range

    private final int populationSize;
    private final int generations;

    public GeneticAlgorithm(int populationSize, int generations) {
        if (populationSize < ELITES + 2 || generations < 1) {
            throw new IllegalArgumentException("population must be at least 4 and generations at least 1");
        }
        this.populationSize = populationSize;
        this.generations = generations;
    }

    @Override
    public String name() { return "Genetic algorithm"; }

    @Override
    public Result search(DesignEvaluator evaluator, DesignSpace space, SystemDesign start, long seed) {
        SplittableRandom rng = new SplittableRandom(seed);
        List<double[]> population = new ArrayList<>();
        population.add(space.genesOf(space.toDesign(space.genesOf(start))));   // seed with today's design
        while (population.size() < populationSize) population.add(space.randomGenes(rng));

        List<ConvergencePoint> convergence = new ArrayList<>();
        Evaluation best = null;
        for (int gen = 0; gen < generations; gen++) {
            // Score the whole generation in parallel (each design is independent).
            List<Evaluation> scored = population.parallelStream()
                    .map(g -> evaluator.evaluate(space.toDesign(g)))
                    .sorted(Comparator.comparingDouble(Evaluation::fitness))
                    .toList();
            if (best == null || scored.get(0).fitness() < best.fitness()) best = scored.get(0);
            double mean = scored.stream().mapToDouble(Evaluation::fitness).average().orElse(0);
            convergence.add(new ConvergencePoint(gen, best.fitness(), mean));

            if (gen < generations - 1) population = nextGeneration(scored, space, rng);
        }
        return new Result(best, convergence);
    }

    private List<double[]> nextGeneration(List<Evaluation> ranked, DesignSpace space, SplittableRandom rng) {
        List<double[]> next = new ArrayList<>();
        for (int i = 0; i < ELITES; i++) next.add(space.genesOf(ranked.get(i).design()));
        while (next.size() < populationSize) {
            double[] mum = space.genesOf(tournament(ranked, rng).design());
            double[] dad = space.genesOf(tournament(ranked, rng).design());
            double[] child = rng.nextDouble() < CROSSOVER_RATE ? blend(mum, dad, rng) : mum;
            mutate(child, space, rng);
            next.add(child);
        }
        return next;
    }

    /** Picks a few designs at random and returns the fittest of them. */
    private static Evaluation tournament(List<Evaluation> ranked, SplittableRandom rng) {
        Evaluation winner = null;
        for (int i = 0; i < TOURNAMENT_SIZE; i++) {
            Evaluation e = ranked.get(rng.nextInt(ranked.size()));
            if (winner == null || e.fitness() < winner.fitness()) winner = e;
        }
        return winner;
    }

    /** Blend crossover (BLX-alpha): each gene is a random value around the parents' two values. */
    private static double[] blend(double[] a, double[] b, SplittableRandom rng) {
        double[] child = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            double lo = Math.min(a[i], b[i]);
            double hi = Math.max(a[i], b[i]);
            double spread = (hi - lo) * BLEND_ALPHA;
            child[i] = lo - spread + rng.nextDouble() * (hi - lo + 2 * spread);
        }
        return child;
    }

    /** Gaussian mutation: add a small bell-curve random change to some genes. */
    private static void mutate(double[] genes, DesignSpace space, SplittableRandom rng) {
        for (int i = 0; i < genes.length; i++) {
            if (rng.nextDouble() < MUTATION_RATE) {
                genes[i] += rng.nextGaussian() * MUTATION_SIZE * space.range(i).width();
            }
        }
    }
}
