package microgrid.village;

import java.util.List;

import microgrid.db.BuildingRecord;

/**
 * Checks the values of a new or edited building BEFORE anything is saved.
 * Every problem becomes an IllegalArgumentException with a plain-English message,
 * which the web layer sends back as HTTP 400.
 */
public class PlacementValidator {

    public static final double MAX_RATED_KW = 500;
    private static final int MAX_NAME_LENGTH = 60;
    private static final int MAX_NOTES_LENGTH = 200;

    private final VillageMap map;

    public PlacementValidator(VillageMap map) {
        this.map = map;
    }

    public String checkName(String name) {
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty()) throw new IllegalArgumentException("Please give the building a name.");
        if (clean.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("The name is too long (at most " + MAX_NAME_LENGTH + " characters).");
        }
        return clean;
    }

    public String checkNotes(String notes) {
        if (notes == null || notes.isBlank()) return null;
        String clean = notes.trim();
        if (clean.length() > MAX_NOTES_LENGTH) {
            throw new IllegalArgumentException("The notes are too long (at most " + MAX_NOTES_LENGTH + " characters).");
        }
        return clean;
    }

    public void checkRatedKw(double ratedKw) {
        if (ratedKw <= 0) throw new IllegalArgumentException("Rated power must be more than 0 kW.");
        if (ratedKw > MAX_RATED_KW) {
            throw new IllegalArgumentException("Rated power can be at most " + (int) MAX_RATED_KW + " kW.");
        }
    }

    /**
     * The building must lie inside the map and must not cover a road, a feature,
     * a power source, the substation or another building.
     *
     * @param ignoreId id of the building being moved (it may overlap its own old place), 0 for a new one
     */
    public void checkArea(Rect area, List<BuildingRecord> buildings, int ignoreId) {
        VillageInfo info = map.info();
        if (!area.fitsInside(info.width(), info.height())) {
            throw new IllegalArgumentException(String.format(
                    "A %d x %d building at tile (%d, %d) does not fit on the map. "
                    + "x must be 0 to %d and y must be 0 to %d.",
                    area.w(), area.h(), area.x(), area.y(),
                    info.width() - area.w(), info.height() - area.h()));
        }
        for (MapItem item : map.obstacles()) {
            if (area.overlaps(item.area())) {
                throw new IllegalArgumentException("That spot overlaps " + describe(item) + ". Please choose free tiles.");
            }
        }
        for (BuildingRecord other : buildings) {
            Rect otherArea = new Rect(other.x(), other.y(), other.w(), other.h());
            if (other.id() != ignoreId && area.overlaps(otherArea)) {
                throw new IllegalArgumentException("That spot overlaps the building '" + other.name()
                        + "'. Please choose free tiles.");
            }
        }
    }

    private static String describe(MapItem item) {
        return switch (item.category()) {
            case "road" -> "the road '" + item.name() + "'";
            case "source" -> "the power source '" + item.name() + "'";
            case "substation" -> "the substation";
            default -> "'" + item.name() + "' (" + item.kind() + ")";
        };
    }
}
