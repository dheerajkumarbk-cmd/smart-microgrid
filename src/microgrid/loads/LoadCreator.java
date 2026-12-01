package microgrid.loads;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * FACTORY PATTERN: creates the right Load subclass from a type name.
 *
 *   Load school = LoadCreator.create("School", 2, "Government School", 25);
 *
 * The rest of the program (database, web, grid) only knows the type as a
 * String and the result as a Load. It never writes "new School(...)" itself,
 * so adding a new building type means: write the subclass + add one line here.
 *
 * (It is called LoadCreator, not LoadFactory, so it is not confused with
 * the Factory building class.)
 */
public final class LoadCreator {

    /** The constructor of a Load subclass, e.g. School::new (a METHOD REFERENCE). */
    @FunctionalInterface
    public interface Constructor {
        Load create(int id, String name, double ratedKw);
    }

    private record Entry(BuildingType info, Constructor constructor) { }

    // key = type name in lower case, so "school" and "School" both work
    private static final Map<String, Entry> TYPES = new LinkedHashMap<>();

    static {   // registered in priority order: Critical first
        register(Hospital::new,     30, 2, 2, "Needs steady power 24 hours a day");
        register(School::new,       25, 3, 2, "Full power during classes (8:00 - 16:00), little at night");
        register(WaterPump::new,    15, 1, 1, "Pumps drinking water from 5:00 - 9:00 and 17:00 - 20:00");
        register(StreetLights::new,  8, 1, 1, "On only when it is dark (18:00 - 6:00)");
        register(Home::new,         15, 2, 1, "Low use at night, peak in the evening (18:00 - 22:00)");
        register(Shop::new,         10, 1, 1, "Open from 9:00 to 21:00");
        register(Factory::new,      60, 3, 2, "Heavy machines during the work shift (6:00 - 21:00)");
    }

    private LoadCreator() { } // only static methods

    /**
     * Type name and priority are not typed twice: we build one sample object and
     * ask it (POLYMORPHISM: each subclass answers getType() and getPriority() itself).
     */
    private static void register(Constructor constructor, double defaultKw, int w, int h, String description) {
        Load sample = constructor.create(0, "sample", defaultKw);
        BuildingType info = new BuildingType(sample.getType(), sample.getPriority(), defaultKw, w, h, description);
        TYPES.put(key(info.type()), new Entry(info, constructor));
    }

    /** Creates a building object of the given type. */
    public static Load create(String type, int id, String name, double ratedKw) {
        Entry entry = TYPES.get(key(type));
        if (entry == null) throw new IllegalArgumentException(unknownTypeMessage(type));
        return entry.constructor().create(id, name, ratedKw);
    }

    /** Looks up the catalogue info of a type (empty if the type is unknown). */
    public static Optional<BuildingType> find(String type) {
        Entry entry = TYPES.get(key(type));
        return entry == null ? Optional.empty() : Optional.of(entry.info());
    }

    /** All known building types, most important first. */
    public static List<BuildingType> allTypes() {
        List<BuildingType> list = new ArrayList<>();
        for (Entry e : TYPES.values()) list.add(e.info());
        return list;
    }

    public static String unknownTypeMessage(String type) {
        List<String> names = new ArrayList<>();
        for (Entry e : TYPES.values()) names.add(e.info().type());
        return "Unknown building type '" + type + "'. Choose one of: " + String.join(", ", names) + ".";
    }

    private static String key(String type) {
        return type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
    }
}
