package microgrid.loads;

import java.util.List;
import java.util.Locale;

/**
 * FACTORY PATTERN: creates the right Load subclass from a type name the user typed.
 * The rest of the program only asks for "a Load"; it never writes "new School(...)" itself.
 * To add a new building type: write the subclass and add one line here.
 */
public final class LoadFactory {

    /** The types the user can choose, in menu order. */
    public static final List<String> TYPES =
            List.of("Hospital", "School", "WaterPump", "StreetLights", "Home", "Shop", "Factory");

    private LoadFactory() { }   // only static methods: no objects of this class

    public static Load create(String type, int id, String name, double ratedKw) {
        return switch (type.trim().toLowerCase(Locale.ROOT)) {
            case "hospital"     -> new Hospital(id, name, ratedKw);
            case "school"       -> new School(id, name, ratedKw);
            case "waterpump"    -> new WaterPump(id, name, ratedKw);
            case "streetlights" -> new StreetLights(id, name, ratedKw);
            case "home"         -> new Home(id, name, ratedKw);
            case "shop"         -> new Shop(id, name, ratedKw);
            case "factory"      -> new Factory(id, name, ratedKw);
            default -> throw new IllegalArgumentException("Unknown building type: " + type);
        };
    }
}
