package microgrid.db;

import java.time.LocalDateTime;
import java.util.List;

import microgrid.loads.LoadCreator;

/**
 * Fills a new database with its starting data ("seeding").
 *  - building_types: always brought up to date from the Java catalogue (LoadCreator).
 *  - buildings: the default village buildings, but ONLY when the table is empty,
 *    so buildings added, edited or removed by the user are kept between runs.
 */
public class DatabaseSeeder {

    static final String SEEDED_AT_KEY = "buildings_seeded_at";

    private final BuildingTypeRepository types;
    private final BuildingRepository buildings;
    private final SettingsRepository settings;

    public DatabaseSeeder(BuildingTypeRepository types, BuildingRepository buildings, SettingsRepository settings) {
        this.types = types;
        this.buildings = buildings;
        this.settings = settings;
    }

    /** @return true when the default buildings were inserted on this run */
    public boolean seed(List<BuildingRecord> defaultBuildings) {
        types.saveAll(LoadCreator.allTypes());   // types first: buildings.type is a FOREIGN KEY to them
        if (buildings.count() > 0) return false;
        buildings.insertAll(defaultBuildings);
        settings.put(SEEDED_AT_KEY, LocalDateTime.now().withNano(0).toString());
        return true;
    }

    /** When the default buildings were last put into the database (empty text if unknown). */
    public static String seededAt(SettingsRepository settings) {
        return settings.get(SEEDED_AT_KEY).orElse("");
    }
}
