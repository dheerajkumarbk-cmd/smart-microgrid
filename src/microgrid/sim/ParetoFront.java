package microgrid.sim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The PARETO FRONT of cost vs reliability: the designs for which you cannot get a
 * lower blackout chance (LOLP) without paying more. Every other design is
 * "dominated": some design on the front is at least as cheap AND at least as reliable.
 * The front shows the real trade-off, so a human can pick their own balance.
 */
public final class ParetoFront {

    private static final int MAX_POINTS = 40;

    private ParetoFront() { }

    /** Non-dominated designs, from cheapest to most reliable (at most 40 points). */
    public static List<Evaluation> of(List<Evaluation> all) {
        List<Evaluation> sorted = new ArrayList<>(all);
        sorted.sort(Comparator.comparingDouble(Evaluation::costRsPerYear).thenComparingDouble(Evaluation::lolpPct));

        List<Evaluation> front = new ArrayList<>();
        double bestLolp = Double.MAX_VALUE;
        for (Evaluation e : sorted) {
            // Walking from cheap to expensive, a design joins only if it is MORE reliable than all cheaper ones.
            if (e.lolpPct() < bestLolp - 1e-9) {
                front.add(e);
                bestLolp = e.lolpPct();
            }
        }
        return thin(front);
    }

    /** Keeps an even spread of points (always the first and last) when the front is long. */
    private static List<Evaluation> thin(List<Evaluation> front) {
        if (front.size() <= MAX_POINTS) return front;
        List<Evaluation> out = new ArrayList<>();
        for (int i = 0; i < MAX_POINTS; i++) {
            out.add(front.get((int) Math.round(i * (front.size() - 1) / (double) (MAX_POINTS - 1))));
        }
        return out;
    }
}
