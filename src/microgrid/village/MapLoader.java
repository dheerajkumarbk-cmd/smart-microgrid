package microgrid.village;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import microgrid.core.JsonFields;
import microgrid.db.BuildingRecord;

/** Reads data/village-map.json into a VillageMap object, using our own JsonParser. */
public final class MapLoader {

    private MapLoader() { }

    public static VillageMap load(Path file) throws IOException {
        JsonFields root = JsonFields.parse(Files.readString(file, StandardCharsets.UTF_8), file.getFileName().toString());

        JsonFields v = root.object("village");
        VillageInfo info = new VillageInfo(v.text("name"), v.text("district"), v.number("lat"), v.number("lon"),
                v.wholeNumber("width"), v.wholeNumber("height"));

        JsonFields s = root.object("substation");
        MapItem substation = new MapItem("substation", "Substation", "substation",
                new Rect(s.wholeNumber("x"), s.wholeNumber("y"), 1, 1));

        List<MapItem> roads = new ArrayList<>();
        for (JsonFields r : root.objects("roads")) {
            roads.add(MapItem.road(r.text("name"), r.wholeNumber("x1"), r.wholeNumber("y1"),
                    r.wholeNumber("x2"), r.wholeNumber("y2")));
        }

        List<MapItem> features = new ArrayList<>();
        for (JsonFields f : root.objects("features")) {
            features.add(new MapItem("feature", f.text("name"), f.text("kind"), area(f)));
        }

        List<MapItem> sources = new ArrayList<>();
        for (JsonFields src : root.objects("sources")) {
            sources.add(new MapItem("source", src.text("name"), src.text("type"), area(src)));
        }

        List<BuildingRecord> buildings = new ArrayList<>();
        for (JsonFields b : root.objects("defaultBuildings")) {
            Rect a = area(b);
            buildings.add(BuildingRecord.unsaved(b.text("name"), b.text("type"), a.x(), a.y(), a.w(), a.h(),
                    b.number("ratedKw"), b.optionalText("notes")));
        }

        return new VillageMap(info, substation, roads, features, sources, buildings);
    }

    private static Rect area(JsonFields item) {
        return new Rect(item.wholeNumber("x"), item.wholeNumber("y"), item.wholeNumber("w"), item.wholeNumber("h"));
    }
}
