package microgrid.loads;

import microgrid.core.JsonBuilder;
import microgrid.core.Priority;

/**
 * Catalogue information about one KIND of building (not one real building).
 * It is saved in the "building_types" table and shown in the "add building" menu.
 *
 * @param type           type name, e.g. "Hospital" (primary key in the database)
 * @param priority       how important this kind of building is
 * @param defaultRatedKw rated power suggested for a new building of this type
 * @param width          default footprint on the map, in tiles
 * @param height         default footprint on the map, in tiles
 * @param description    one plain-English sentence for the user
 */
public record BuildingType(String type, Priority priority, double defaultRatedKw,
                           int width, int height, String description) {

    public String toJson() {
        return new JsonBuilder()
                .add("type", type)
                .add("priority", priority.getLabel())
                .add("priorityRank", priority.getRank())
                .add("defaultRatedKw", defaultRatedKw)
                .add("w", width)
                .add("h", height)
                .add("description", description)
                .build();
    }
}
