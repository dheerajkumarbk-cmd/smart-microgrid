package microgrid.village;

import microgrid.core.JsonBuilder;

/**
 * Something fixed on the village map that buildings may not overlap:
 * a road, a natural feature, a power source or the substation.
 *
 * @param category "road", "feature", "source" or "substation"
 * @param kind     detail: pond/trees/field/park for features, Solar/Wind/... for sources
 * @param area     the tiles it covers
 */
public record MapItem(String category, String name, String kind, Rect area) {

    /** A road is a straight line of tiles from (x1, y1) to (x2, y2). */
    public static MapItem road(String name, int x1, int y1, int x2, int y2) {
        if (x1 != x2 && y1 != y2) {
            throw new IllegalArgumentException("Road '" + name + "' must be straight (horizontal or vertical)");
        }
        Rect area = new Rect(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x2 - x1) + 1, Math.abs(y2 - y1) + 1);
        return new MapItem("road", name, "road", area);
    }

    /** Road JSON as in the API: {"name", "x1", "y1", "x2", "y2"}. */
    public String roadJson() {
        return new JsonBuilder()
                .add("name", name)
                .add("x1", area.x()).add("y1", area.y())
                .add("x2", area.x() + area.w() - 1).add("y2", area.y() + area.h() - 1)
                .build();
    }

    /** Feature JSON as in the API: {"name", "kind", "x", "y", "w", "h"}. */
    public String featureJson() {
        return new JsonBuilder()
                .add("name", name)
                .add("kind", kind)
                .add("x", area.x()).add("y", area.y()).add("w", area.w()).add("h", area.h())
                .build();
    }
}
