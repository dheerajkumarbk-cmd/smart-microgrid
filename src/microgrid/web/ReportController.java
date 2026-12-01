package microgrid.web;

import java.util.ArrayList;
import java.util.List;

import microgrid.core.Json;
import microgrid.core.JsonBuilder;
import microgrid.db.BuildingRepository;
import microgrid.db.DatabaseSeeder;
import microgrid.db.DaySummary;
import microgrid.db.PrioritySummary;
import microgrid.db.ReadingRepository;
import microgrid.db.SettingsRepository;

/** API for reports built with SQL aggregate queries (GROUP BY, SUM, AVG, COUNT, JOIN). */
public class ReportController {

    private static final int DEFAULT_DAYS = 7;
    private static final int MAX_DAYS = 365;

    private final ReadingRepository readings;
    private final BuildingRepository buildings;
    private final SettingsRepository settings;

    public ReportController(ReadingRepository readings, BuildingRepository buildings, SettingsRepository settings) {
        this.readings = readings;
        this.buildings = buildings;
        this.settings = settings;
    }

    public void registerRoutes(Router router) {
        router.get("/api/reports/summary", req -> {
            int days = req.queryInt("days", DEFAULT_DAYS);
            if (days < 1 || days > MAX_DAYS) {
                throw new IllegalArgumentException("Parameter 'days' must be between 1 and " + MAX_DAYS + ".");
            }
            return Response.ok(summaryJson(days));
        });
    }

    private String summaryJson(int days) {
        List<String> dayItems = new ArrayList<>();
        for (DaySummary d : readings.dailySummaries(days)) dayItems.add(d.toJson());
        List<String> priorityItems = new ArrayList<>();
        for (PrioritySummary p : buildings.summaryByPriority()) priorityItems.add(p.toJson());

        return new JsonBuilder()
                .addRaw("days", Json.array(dayItems))
                .addRaw("totals", readings.overallSummary().addTo(new JsonBuilder()).build())
                .addRaw("buildingsByPriority", Json.array(priorityItems))
                .add("buildingsSeededAt", DatabaseSeeder.seededAt(settings))
                .build();
    }
}
