package microgrid.sim;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.Semaphore;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import microgrid.core.Json;
import microgrid.grid.Microgrid;
import microgrid.notify.Notifier;

/**
 * HTTP entry point of the SIMULATION LAB (mounted at /api/sim/):
 *   POST /api/sim/montecarlo  smart vs baseline over many random scenarios
 *   POST /api/sim/optimize    genetic algorithm (or simulated annealing) for equipment sizes
 *   GET  /api/sim/impact      monthly business value of the smart controller (cached)
 *   POST /api/sim/apply       not supported: the live grid's equipment cannot be resized
 *
 * Every study works on a GridModel snapshot, so the live grid is only READ, once.
 * At most two heavy studies run at the same time, so the dashboard stays responsive.
 */
public class SimulationApiHandler implements HttpHandler {

    private static final int MAX_BODY_BYTES = 16 * 1024;
    private static final int MAX_RUNS = 2000;
    private static final int MAX_DAYS = 30;
    private static final int OPTIMIZER_RUNS_PER_DESIGN = 40;
    private static final int OPTIMIZER_DAYS = 7;

    private final Microgrid grid;
    private final Notifier notifier;
    private final MonteCarloRunner runner = new MonteCarloRunner(new SmartController(true), new BaselineController());
    private final MonteCarloRunner liveRulesRunner = new MonteCarloRunner(new SmartController(false), new BaselineController());
    private final ImpactEstimator impact = new ImpactEstimator(runner, Path.of("data", "prices.properties"));
    private final Semaphore heavyWork = new Semaphore(2);

    public SimulationApiHandler(Microgrid grid, Notifier notifier) {
        this.grid = grid;
        this.notifier = notifier;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        String action = path.substring(path.lastIndexOf('/') + 1);
        String method = ex.getRequestMethod().toUpperCase(Locale.ROOT);

        try {
            switch (action) {
                case "montecarlo" -> {
                    if (!allow(ex, method, "POST")) return;
                    String body = HttpJson.readBody(ex, MAX_BODY_BYTES);
                    heavy(ex, () -> monteCarlo(RequestBody.parse(body)));
                }
                case "optimize" -> {
                    if (!allow(ex, method, "POST")) return;
                    String body = HttpJson.readBody(ex, MAX_BODY_BYTES);
                    heavy(ex, () -> optimize(RequestBody.parse(body)));
                }
                case "impact" -> {
                    if (!allow(ex, method, "GET")) return;
                    heavy(ex, () -> impact.estimate(GridModel.of(grid)));
                }
                case "apply" -> {
                    if (!allow(ex, method, "POST")) return;
                    HttpJson.send(ex, 501, Json.error("Changing the size of the live equipment is not supported. "
                            + "Use the optimiser's result as a planning recommendation."));
                }
                default -> HttpJson.send(ex, 404, Json.error("Unknown simulation endpoint: " + action));
            }
        } catch (IllegalArgumentException bad) {
            HttpJson.send(ex, 400, Json.error(bad.getMessage()));
        } catch (RuntimeException failure) {
            HttpJson.send(ex, 500, Json.error("The simulation failed unexpectedly. Please try again."));
        }
    }

    /** Sends 405 and returns false when the method is wrong. */
    private static boolean allow(HttpExchange ex, String method, String expected) throws IOException {
        if (method.equals(expected)) return true;
        ex.getResponseHeaders().set("Allow", expected);
        HttpJson.send(ex, 405, Json.error("Use " + expected + " for this endpoint."));
        return false;
    }

    /** A study that produces JSON text. */
    private interface Study {
        String run();
    }

    /** Runs a study unless too many are already running (then 429). */
    private void heavy(HttpExchange ex, Study study) throws IOException {
        if (!heavyWork.tryAcquire()) {
            HttpJson.send(ex, 429, Json.error("The simulation lab is busy with other studies. Try again in a few seconds."));
            return;
        }
        String json;
        try {
            json = study.run();
        } finally {
            heavyWork.release();
        }
        HttpJson.send(ex, 200, json);
    }

    // ----- POST /api/sim/montecarlo -----

    private String monteCarlo(RequestBody body) {
        GridModel model = GridModel.of(grid);
        model = model.withDesign(sizesFrom(body, model.design()));
        ScenarioSettings settings = new ScenarioSettings(
                body.clampedInt("runs", 500, 1, MAX_RUNS),
                body.clampedInt("days", 7, 1, MAX_DAYS),
                weatherFrom(body),
                body.number("demandNoisePct", 8, 0, 50),
                body.number("failureRatePct", 2, 0, 50),
                body.seed("seed", 42));
        if (model.buildings().isEmpty()) {
            throw new IllegalArgumentException("No building is connected, so there is nothing to simulate.");
        }
        // "nightReserve": false compares the exact live-dashboard rules instead of the look-ahead version.
        MonteCarloRunner chosen = body.flag("nightReserve", true) ? runner : liveRulesRunner;
        return chosen.run(model, settings).toJson();
    }

    private static SystemDesign sizesFrom(RequestBody body, SystemDesign now) {
        return now.resize(
                body.number("solarKw", now.solarKw(), 0, 5000),
                body.number("batteryKwh", now.batteryKwh(), 0, 20000),
                body.number("dieselKw", now.dieselKw(), 0, 2000));
    }

    private static WeatherMix weatherFrom(RequestBody body) {
        if (!body.has("weather")) return WeatherMix.TYPICAL;
        RequestBody w = body.object("weather");
        return new WeatherMix(
                w.number("sunny", 0, 0, 1000),
                w.number("cloudy", 0, 0, 1000),
                w.number("stormy", 0, 0, 1000));
    }

    // ----- POST /api/sim/optimize -----

    private String optimize(RequestBody body) {
        long start = System.nanoTime();
        GridModel model = GridModel.of(grid);
        if (model.buildings().isEmpty()) {
            throw new IllegalArgumentException("No building is connected, so there is nothing to optimise.");
        }
        Objective objective = Objective.parse(body.text("objective", "balanced"));
        int generations = body.clampedInt("generations", 40, 1, 100);
        int population = body.clampedInt("population", 30, 4, 60);
        long seed = body.seed("seed", 7);

        DesignSpace space = new DesignSpace(
                body.range("solarKwRange", 50, 1500, 5000, 5),
                body.range("batteryKwhRange", 0, 2000, 20000, 10),
                body.range("dieselKwRange", 0, 250, 2000, 5),
                model.design());
        RequestBody capex = body.object("capexRsPerKw");
        CostModel costs = new CostModel(
                capex.number("solar", CostModel.DEFAULT.solarRsPerKw(), 0, 1e7),
                capex.number("battery", CostModel.DEFAULT.batteryRsPerKwh(), 0, 1e7),
                capex.number("diesel", CostModel.DEFAULT.dieselRsPerKw(), 0, 1e7));
        ScenarioSettings settings = new ScenarioSettings(OPTIMIZER_RUNS_PER_DESIGN, OPTIMIZER_DAYS, weatherFrom(body),
                body.number("demandNoisePct", 8, 0, 50), body.number("failureRatePct", 2, 0, 50), seed);

        Optimizer optimizer = switch (body.text("algorithm", "ga").toLowerCase(Locale.ROOT)) {
            case "ga", "genetic" -> new GeneticAlgorithm(population, generations);
            case "sa", "annealing" -> new SimulatedAnnealing(population, generations);
            default -> throw new IllegalArgumentException("algorithm must be \"ga\" or \"sa\".");
        };

        DesignEvaluator evaluator = new DesignEvaluator(model, settings, objective, costs);
        Evaluation current = evaluator.evaluate(model.design());
        Optimizer.Result result = optimizer.search(evaluator, space, model.design(), seed);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        Evaluation best = result.best();
        notifier.notify(Notifier.Level.INFO, "Design study finished", String.format(Locale.US,
                "Best design: %.0f kW solar, %.0f kWh battery, %.0f kW diesel, about Rs %.0f per year.",
                best.design().solarKw(), best.design().batteryKwh(), best.design().dieselKw(), best.costRsPerYear()),
                -1);
        return new OptimizationReport(optimizer.name(), objective, best, current, result.convergence(),
                ParetoFront.of(evaluator.evaluated()), evaluator.evaluated().size(),
                settings.runs(), settings.days(), elapsedMs).toJson();
    }
}
