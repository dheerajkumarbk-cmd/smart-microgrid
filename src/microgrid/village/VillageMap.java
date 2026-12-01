package microgrid.village;

import java.util.ArrayList;
import java.util.List;

import microgrid.db.BuildingRecord;

/**
 * The fixed layout of the village, read from data/village-map.json at every start.
 * Buildings are NOT part of the layout: they live in the database. The file only
 * provides the default buildings that are put into an empty database once.
 */
public record VillageMap(VillageInfo info, MapItem substation, List<MapItem> roads, List<MapItem> features,
                         List<MapItem> sources, List<BuildingRecord> defaultBuildings) {

    public VillageMap {
        roads = List.copyOf(roads);                       // immutable copies
        features = List.copyOf(features);
        sources = List.copyOf(sources);
        defaultBuildings = List.copyOf(defaultBuildings);
    }

    /** Everything a building may not overlap (except other buildings). */
    public List<MapItem> obstacles() {
        List<MapItem> all = new ArrayList<>();
        all.add(substation);
        all.addAll(roads);
        all.addAll(features);
        all.addAll(sources);
        return all;
    }
}
