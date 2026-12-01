package microgrid.web;

import java.util.ArrayList;
import java.util.List;

import microgrid.core.Json;
import microgrid.core.JsonBuilder;
import microgrid.core.JsonFields;
import microgrid.core.Weather;
import microgrid.db.BuildingRecord;
import microgrid.db.BuildingTypeRepository;
import microgrid.grid.Microgrid;
import microgrid.loads.BuildingType;
import microgrid.loads.Load;
import microgrid.sources.Battery;
import microgrid.sources.DieselGenerator;
import microgrid.sources.PowerSource;
import microgrid.village.BuildingChanges;
import microgrid.village.BuildingService;
import microgrid.village.MapItem;
import microgrid.village.NewBuilding;
import microgrid.village.VillageMap;

/**
 * API for the village map and its buildings.
 * The fixed layout comes from the map file; buildings come from the database
 * and are combined with live values (demand, powered) from the simulation.
 */
public class VillageController {

    private final VillageMap map;
    private final Microgrid grid;
    private final BuildingService buildings;
    private final BuildingTypeRepository types;

    public VillageController(VillageMap map, Microgrid grid, BuildingService buildings, BuildingTypeRepository types) {
        this.map = map;
        this.grid = grid;
        this.buildings = buildings;
        this.types = types;
    }

    public void registerRoutes(Router router) {
        router.get("/api/map", req -> Response.ok(mapJson()));
        router.get("/api/building-types", req -> Response.ok(typesJson()));
        router.get("/api/buildings", req -> Response.ok(buildingsJson()));
        router.post("/api/buildings", req -> Response.created(buildingJson(buildings.add(readNew(req.jsonBody())))));
        router.get("/api/buildings/{id}", req -> Response.ok(buildingJson(buildings.get(req.pathInt("id")))));
        router.put("/api/buildings/{id}", req ->
                Response.ok(buildingJson(buildings.update(req.pathInt("id"), readChanges(req.jsonBody())))));
        router.delete("/api/buildings/{id}", req -> {
            buildings.delete(req.pathInt("id"));
            return Response.okTrue();
        });
        router.post("/api/buildings/{id}/toggle", req -> Response.ok(buildingJson(buildings.toggle(req.pathInt("id")))));
    }

    // ---------------- reading request bodies ----------------

    private static NewBuilding readNew(JsonFields body) {
        return new NewBuilding(body.text("name"), body.text("type"), body.wholeNumber("x"), body.wholeNumber("y"),
                body.has("ratedKw") ? body.number("ratedKw") : null, body.optionalText("notes"));
    }

    private static BuildingChanges readChanges(JsonFields body) {
        return new BuildingChanges(
                body.optionalText("name"),
                body.has("ratedKw") ? body.number("ratedKw") : null,
                body.has("x") ? body.wholeNumber("x") : null,
                body.has("y") ? body.wholeNumber("y") : null,
                body.optionalText("notes"));
    }

    // ---------------- building JSON ----------------

    /** Stored data (position, notes, dates) + live data from the simulation (demand, powered). */
    private String buildingJson(BuildingRecord b) {
        Load live = findLoad(b.id());
        int hour = grid.getHour();
        return new JsonBuilder()
                .add("id", b.id())
                .add("name", b.name())
                .add("type", b.type())
                .add("x", b.x()).add("y", b.y()).add("w", b.w()).add("h", b.h())
                .add("ratedKw", b.ratedKw())
                .add("demand", live == null ? 0 : live.getDemand(hour))
                .add("priority", live == null ? "" : live.getPriority().getLabel())
                .add("priorityRank", live == null ? 0 : live.getPriority().getRank())
                .add("connected", b.connected())
                .add("powered", live != null && live.isPowered())
                .add("notes", b.notes())
                .add("createdAt", b.createdAt())
                .build();
    }

    private Load findLoad(int id) {
        for (Load l : grid.getLoads()) {
            if (l.getId() == id) return l;
        }
        return null;
    }

    private String buildingsJson() {
        List<String> items = new ArrayList<>();
        for (BuildingRecord b : buildings.all()) items.add(buildingJson(b));
        return Json.array(items);
    }

    private String typesJson() {
        List<String> items = new ArrayList<>();
        for (BuildingType t : types.findAll()) items.add(t.toJson());
        return Json.array(items);
    }

    // ---------------- map JSON ----------------

    private String mapJson() {
        List<String> roads = new ArrayList<>();
        for (MapItem r : map.roads()) roads.add(r.roadJson());
        List<String> features = new ArrayList<>();
        for (MapItem f : map.features()) features.add(f.featureJson());

        int hour = grid.getHour();
        Weather weather = grid.getWeather();
        List<PowerSource> liveSources = grid.getSources();
        List<String> sources = new ArrayList<>();
        for (MapItem s : map.sources()) sources.add(sourceJson(s, liveSources, hour, weather));

        MapItem sub = map.substation();
        return new JsonBuilder()
                .addRaw("village", map.info().toJson())
                .addRaw("substation", new JsonBuilder().add("x", sub.area().x()).add("y", sub.area().y()).build())
                .addRaw("roads", Json.array(roads))
                .addRaw("features", Json.array(features))
                .addRaw("sources", Json.array(sources))
                .addRaw("buildings", buildingsJson())
                .build();
    }

    /** Map position of a source + its live values (matched by type: Solar, Wind, Battery, Diesel). */
    private static String sourceJson(MapItem placement, List<PowerSource> liveSources, int hour, Weather weather) {
        JsonBuilder json = new JsonBuilder()
                .add("name", placement.name())
                .add("type", placement.kind())
                .add("x", placement.area().x()).add("y", placement.area().y())
                .add("w", placement.area().w()).add("h", placement.area().h());
        for (PowerSource s : liveSources) {
            if (!s.getType().equalsIgnoreCase(placement.kind())) continue;
            boolean running = s instanceof DieselGenerator d ? d.isOn() : s.getOutputKw() > 0.05;
            json.add("output", s.getOutputKw())
                .add("available", s.getAvailablePower(hour, weather))
                .add("capacity", s.getCapacityKw())
                .add("running", running)
                .addRaw("chargePercent", s instanceof Battery b ? Json.num(b.getChargePercent()) : "null");
            break;
        }
        return json.build();
    }
}
