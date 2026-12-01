package microgrid.web;

import java.util.Locale;

import microgrid.core.Weather;
import microgrid.grid.Microgrid;
import microgrid.village.BuildingService;

/**
 * API for the simulation clock and the weather.
 * Each endpoint changes the grid (or not) and answers with the full grid state.
 * GET is kept for these actions so the original dashboard links keep working; POST also works.
 */
public class SimulationController {

    private final Microgrid grid;
    private final BuildingService buildings;

    public SimulationController(Microgrid grid, BuildingService buildings) {
        this.grid = grid;
        this.buildings = buildings;
    }

    public void registerRoutes(Router router) {
        router.get("/api/state", req -> state());
        action(router, "/api/next", req -> {
            grid.nextHour();
            return state();
        });
        action(router, "/api/reset", req -> {
            grid.reset();
            return state();
        });
        action(router, "/api/weather", req -> {
            grid.setWeather(parseWeather(req.requiredQuery("value")));
            return state();
        });
        action(router, "/api/toggle", req -> {
            buildings.toggleByName(req.requiredQuery("name"));
            return state();
        });
    }

    /** Registers the same handler for GET and POST. */
    private static void action(Router router, String path, Router.Handler handler) {
        router.get(path, handler);
        router.post(path, handler);
    }

    private Response state() {
        return Response.ok(grid.toJson());
    }

    private static Weather parseWeather(String value) {
        try {
            return Weather.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown weather '" + value + "'. Use SUNNY, CLOUDY or STORMY.");
        }
    }
}
