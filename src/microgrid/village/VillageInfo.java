package microgrid.village;

import microgrid.core.JsonBuilder;

/** Name and location of the village, and the size of its map in tiles. */
public record VillageInfo(String name, String district, double lat, double lon, int width, int height) {

    public String toJson() {
        return new JsonBuilder()
                .add("name", name)
                .add("district", district)
                .add("lat", lat)
                .add("lon", lon)
                .add("width", width)
                .add("height", height)
                .build();
    }
}
