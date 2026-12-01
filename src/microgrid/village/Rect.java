package microgrid.village;

/**
 * A rectangle of map tiles: top-left tile (x, y) and a size of w x h tiles.
 * Used for everything on the map: buildings, sources, features and roads.
 */
public record Rect(int x, int y, int w, int h) {

    /** Do the two rectangles share at least one tile? */
    public boolean overlaps(Rect other) {
        return x < other.x + other.w && other.x < x + w
            && y < other.y + other.h && other.y < y + h;
    }

    /** Is the whole rectangle inside a map of the given size? */
    public boolean fitsInside(int mapWidth, int mapHeight) {
        return x >= 0 && y >= 0 && x + w <= mapWidth && y + h <= mapHeight;
    }
}
